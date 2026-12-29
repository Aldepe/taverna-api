package io.github.aldepe.taverna.story.domain;

import static io.github.aldepe.taverna.story.domain.Pages.EVERYBODY;
import static io.github.aldepe.taverna.story.domain.Pages.NOW;
import static io.github.aldepe.taverna.story.domain.Pages.only;
import static io.github.aldepe.taverna.story.domain.Pages.page;
import static io.github.aldepe.taverna.story.domain.Pages.piece;
import static io.github.aldepe.taverna.story.domain.Pages.scene;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.MapId;
import io.github.aldepe.taverna.shared.RefusedException;
import io.github.aldepe.taverna.shared.Viewer;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.IntStream;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.Test;

class StoryTest {

    private static final AccountId JON = AccountId.random();
    private static final AccountId LUCIA = AccountId.random();

    private static void refuses(StoryProblem problem, ThrowingCallable what) {
        assertThatThrownBy(what)
                .isInstanceOfSatisfying(
                        RefusedException.class,
                        refusal -> assertThat(refusal.reason()).isEqualTo(problem));
    }

    private static Cover cover(
            List<String> tags,
            Optional<PageStatus> status,
            Optional<MapId> map,
            Optional<Weather> weather,
            Optional<LocalDate> heldOn) {
        return new Cover("Un título", "", tags, status, map, weather, heldOn, Focus.MIDDLE);
    }

    @Test
    void eachKindHasItsOwnThings() {
        var map = Optional.of(new MapId(UUID.randomUUID()));
        var day = Optional.of(LocalDate.of(2027, 1, 9));
        var dust = Optional.of(Weather.DUST);

        scene("Una").covered(cover(List.of(), Optional.of(PageStatus.READY), map, dust, Optional.empty()));
        page(PageKind.SESSION, "Una")
                .covered(cover(List.of(), Optional.of(PageStatus.DONE), Optional.empty(), Optional.empty(), day));
        page(PageKind.QUEST, "Una")
                .covered(cover(
                        List.of(),
                        Optional.of(PageStatus.FAILED),
                        Optional.empty(),
                        Optional.empty(),
                        Optional.empty()));

        for (var wrong : List.of(
                cover(List.of(), Optional.of(PageStatus.DRAFT), Optional.empty(), Optional.empty(), Optional.empty()),
                cover(List.of(), Optional.empty(), map, Optional.empty(), Optional.empty()),
                cover(List.of(), Optional.empty(), Optional.empty(), dust, Optional.empty()),
                cover(List.of(), Optional.empty(), Optional.empty(), Optional.empty(), day))) {
            refuses(
                    StoryProblem.PAGE_NOT_VALID,
                    () -> page(PageKind.PERSON, "Una").covered(wrong));
        }
        refuses(
                StoryProblem.PAGE_NOT_VALID,
                () -> scene("Una")
                        .covered(cover(List.of(), Optional.of(PageStatus.FAILED), map, dust, Optional.empty())));
    }

    @Test
    void theTagsAreCleanAndOnlyOnce() {
        var tags = cover(
                        List.of(" Villano ", "faro", "villano", "de  la   costa"),
                        Optional.empty(),
                        Optional.empty(),
                        Optional.empty(),
                        Optional.empty())
                .tags();

        assertThat(tags).containsExactly("de la costa", "faro", "Villano");
        refuses(
                StoryProblem.TAGS_NOT_VALID,
                () -> cover(
                        IntStream.range(0, 13).mapToObj(i -> "t" + i).toList(),
                        Optional.empty(),
                        Optional.empty(),
                        Optional.empty(),
                        Optional.empty()));
    }

    @Test
    void theNotesAndTheTasksCannotBeShownNotEvenByMistake() {
        for (var kind : List.of(PieceKind.NOTE, PieceKind.TASK)) {
            refuses(StoryProblem.NEVER_SHOWN, () -> piece(scene("Una"), kind, "Algo", EVERYBODY));
            refuses(StoryProblem.NEVER_SHOWN, () -> piece(scene("Una"), kind, "Algo", only(JON)));
        }
    }

    @Test
    void theMomentOnlyChangesWhenSomebodyNewFindsOut() {
        var later = NOW.plusSeconds(60);
        var jon = only(JON);

        assertThat(jon.and(Readers.only(Set.of(JON), later))).isEqualTo(jon);
        assertThat(jon.and(Readers.only(Set.of(LUCIA), later))).isEqualTo(Readers.only(Set.of(JON, LUCIA), later));
        assertThat(jon.and(Readers.everybody(later))).isEqualTo(Readers.everybody(later));
        assertThat(EVERYBODY.and(jon)).isEqualTo(EVERYBODY);

        assertThat(EVERYBODY.changedTo(Readers.only(Set.of(JON), later))).isEqualTo(only(JON));
        assertThat(jon.changedTo(Readers.only(Set.of(LUCIA), later))).isEqualTo(Readers.only(Set.of(LUCIA), later));
        assertThat(jon.changedTo(new Readers(false, Set.of(), Optional.of(later))))
                .isEqualTo(Readers.NOBODY);
    }

    @Test
    void theIndexOfAPlayerOnlyHasWhatTheyKnow() {
        var chapter = page(PageKind.CHAPTER, "La traición");
        var known = scene("La puerta").in(Optional.of(chapter.id()), 0).shownTo(EVERYBODY);
        var hidden = scene("La cueva").in(Optional.of(chapter.id()), 1);
        var story = new Story(
                List.of(chapter, known, hidden),
                List.of(),
                Stage.empty(Pages.CAMPAIGN).showing(Optional.of(hidden.id())));

        var forJon = story.seenBy(new Viewer(JON, false));

        assertThat(forJon.covers()).extracting(SeenCover::title).containsExactly("La puerta");
        assertThat(forJon.covers().getFirst().parent()).isEmpty();
        assertThat(forJon.stage().scene()).isEmpty();
        assertThat(forJon.toString()).doesNotContain("traición", "cueva");
        assertThat(story.seenBy(new Viewer(LUCIA, true)).covers()).hasSize(3);
    }

    @Test
    void aNoteIsOfItsAuthorAndOfTheDmUntilItIsShared() {
        var note = new Note(
                new NoteId(UUID.randomUUID()),
                Pages.CAMPAIGN,
                JON,
                Optional.empty(),
                "",
                new MarkedText("Creo que miente"),
                false,
                Optional.of(JON),
                NOW,
                0);
        var dm = new Viewer(AccountId.random(), true);
        var jon = new Viewer(JON, false);
        var lucia = new Viewer(LUCIA, false);

        assertThat(note.visibleTo(jon)).isTrue();
        assertThat(note.visibleTo(dm)).isTrue();
        assertThat(note.visibleTo(lucia)).isFalse();
        assertThat(note.obeys(dm)).isFalse();

        var shared = note.changed(JON, NOW, "", note.text(), true);
        assertThat(shared.visibleTo(lucia)).isTrue();
        assertThat(shared.obeys(lucia)).isTrue();
        refuses(StoryProblem.NOT_YOUR_NOTE, () -> shared.changed(LUCIA, NOW, "", note.text(), false));
    }

    @Test
    void aNoteDoesNotTellAboutAPageThatTheOthersDoNotKnow() {
        var secret = page(PageKind.PERSON, "Elvira");
        var note = new Note(
                new NoteId(UUID.randomUUID()),
                Pages.CAMPAIGN,
                JON,
                Optional.of(secret.id()),
                "",
                new MarkedText("[Ella](page:" + secret.id() + ") otra vez"),
                true,
                Optional.of(JON),
                NOW,
                0);

        var forLucia = note.seenBy(new Viewer(LUCIA, false), new Shown(Map.of(secret.id(), only(JON))))
                .orElseThrow();

        assertThat(forLucia.page()).isEmpty();
        assertThat(forLucia.text().value()).isEqualTo("Ella otra vez");
    }
}
