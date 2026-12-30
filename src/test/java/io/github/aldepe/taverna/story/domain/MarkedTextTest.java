package io.github.aldepe.taverna.story.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.github.aldepe.taverna.shared.PageId;
import io.github.aldepe.taverna.shared.RefusedException;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/** The web reads the same marks, and its tests have the same examples. */
class MarkedTextTest {

    private static final PageId ELVIRA = new PageId(UUID.fromString("6f1c0a52-3c1e-4b8e-9a51-0d7f5b7c1a11"));
    private static final PageId FARO = new PageId(UUID.fromString("0b9d6a3e-7f42-4f0e-8a77-52b1f3a9c022"));
    private static final String MENTIONS = "Habla [Elvira](page:" + ELVIRA + ") en [el faro](page:" + FARO + ").";

    @Test
    void theMarksAreNotPartOfWhatSomebodyReads() {
        assertThat(new MarkedText("## La puerta\n\nEstá **abierta**, y huele a *aceite*.").plain())
                .isEqualTo("La puerta\n\nEstá abierta, y huele a aceite.");
        assertThat(new MarkedText("- una cuerda\n- dos *velas*\n\n1. subir\n12. bajar").plain())
                .isEqualTo("una cuerda\ndos velas\n\nsubir\nbajar");
        assertThat(new MarkedText(MENTIONS).plain()).isEqualTo("Habla Elvira en el faro.");
    }

    @Test
    void aBarInFrontOfAMarkMakesItANormalLetter() {
        assertThat(new MarkedText("5 \\* 3 \\*\\*no\\*\\* \\[esto\\](page:" + ELVIRA + ")").plain())
                .isEqualTo("5 * 3 **no** [esto](page:" + ELVIRA + ")");
        assertThat(new MarkedText("\\- no es una lista\n\\## ni un título\nC:\\\\temp").plain())
                .isEqualTo("- no es una lista\n## ni un título\nC:\\temp");
    }

    @Test
    void itKnowsWhichPagesItPointsAt() {
        assertThat(new MarkedText(MENTIONS).mentions()).containsExactly(ELVIRA, FARO);
        assertThat(new MarkedText("\\[Elvira](page:" + ELVIRA + ") [x](page:nada) [](page:" + FARO + ")").mentions())
                .isEmpty();
        assertThat(new MarkedText("[Elvira \\[la farera\\]](page:" + ELVIRA + ")").mentions())
                .containsExactly(ELVIRA);
    }

    @Test
    void whoeverDoesNotKnowAPageOnlyGetsTheName() {
        var text = new MarkedText(MENTIONS).pointingOnlyAt(FARO::equals);

        assertThat(text.value()).isEqualTo("Habla Elvira en [el faro](page:" + FARO + ").");
        assertThat(text.value()).doesNotContain(ELVIRA.toString());
        assertThat(new MarkedText("**[Elvira \\*](page:" + ELVIRA + ")** $1 \\\\")
                        .pointingOnlyAt(page -> false)
                        .value())
                .isEqualTo("**Elvira \\*** $1 \\\\");
    }

    @Test
    void itHasALimit() {
        assertThat(new MarkedText("a".repeat(8000)).value()).hasSize(8000);
        assertThatThrownBy(() -> new MarkedText("a".repeat(8001)))
                .isInstanceOfSatisfying(
                        RefusedException.class,
                        refusal -> assertThat(refusal.reason()).isEqualTo(StoryProblem.TEXT_TOO_LONG));
    }

    /** A pattern that goes back and forth would take minutes with this. */
    @Test
    void aStrangeTextTakesNoTime() {
        for (var strange : new String[] {"[", "*", "\\", "[a", "[\\", "](page:", "- ", "1. "}) {
            var text = new MarkedText("x" + strange.repeat(8000 / strange.length() - 1));
            assertThat(text.plain().length()).isLessThanOrEqualTo(8000);
            assertThat(text.mentions()).isEmpty();
        }
    }
}
