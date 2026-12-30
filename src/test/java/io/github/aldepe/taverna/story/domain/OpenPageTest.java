package io.github.aldepe.taverna.story.domain;

import static io.github.aldepe.taverna.story.domain.Pages.EVERYBODY;
import static io.github.aldepe.taverna.story.domain.Pages.alias;
import static io.github.aldepe.taverna.story.domain.Pages.link;
import static io.github.aldepe.taverna.story.domain.Pages.only;
import static io.github.aldepe.taverna.story.domain.Pages.page;
import static io.github.aldepe.taverna.story.domain.Pages.piece;
import static io.github.aldepe.taverna.story.domain.Pages.scene;
import static java.util.stream.Collectors.toMap;
import static org.assertj.core.api.Assertions.assertThat;

import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.Viewer;
import io.github.aldepe.taverna.story.domain.StoryEvent.PageChanged;
import io.github.aldepe.taverna.story.domain.StoryEvent.StageChanged;
import io.github.aldepe.taverna.story.domain.StoryNews.PageGone;
import io.github.aldepe.taverna.story.domain.StoryNews.PageSeen;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.EnumSource.Mode;

/** What each person gets of a page. If something here fails, a secret is out. */
class OpenPageTest {

    private static final Viewer DM = new Viewer(AccountId.random(), true);
    private static final Viewer JON = new Viewer(AccountId.random(), false);
    private static final Viewer LUCIA = new Viewer(AccountId.random(), false);

    private static OpenPage open(Page page, List<Piece> pieces, Page... others) {
        return new OpenPage(
                page,
                pieces,
                Set.of(),
                List.of(page),
                new Shown(Stream.of(others).collect(toMap(Page::id, Page::readers))));
    }

    private static List<String> textsFor(Viewer viewer, OpenPage page) {
        return page.seenBy(viewer).orElseThrow().pieces().stream()
                .map(piece -> piece.text().value())
                .toList();
    }

    @Test
    void aPageThatHasNotBeenShownDoesNotExistForAPlayer() {
        var door = scene("La puerta del faro");
        var pieces = List.of(piece(door, PieceKind.TEXT, "Huele a sal", EVERYBODY));

        assertThat(open(door, pieces).seenBy(JON)).isEmpty();
        assertThat(open(door, pieces).seenBy(DM)).isPresent();
        assertThat(textsFor(JON, open(door.shownTo(EVERYBODY), pieces))).containsExactly("Huele a sal");
    }

    @Test
    void aPlayerOnlyGetsThePiecesThatHaveBeenShown() {
        var door = scene("La puerta del faro").shownTo(EVERYBODY);
        var page = open(
                door,
                List.of(
                        piece(door, PieceKind.TEXT, "La puerta está abierta", EVERYBODY),
                        piece(door, PieceKind.TEXT, "Arriba hay alguien", Readers.NOBODY),
                        piece(door, PieceKind.SECRET, "Elvira está muerta", only(LUCIA.account())),
                        piece(door, PieceKind.NOTE, "Percepción CD 13", Readers.NOBODY)));

        assertThat(textsFor(DM, page)).hasSize(4);
        assertThat(textsFor(JON, page)).containsExactly("La puerta está abierta");
        assertThat(textsFor(LUCIA, page)).containsExactly("La puerta está abierta", "Elvira está muerta");
    }

    @Test
    void whatOnlySomeKnowSaysSo() {
        var door = scene("La puerta del faro").shownTo(EVERYBODY);
        var page = open(
                door,
                List.of(
                        piece(door, PieceKind.TEXT, "Para todos", EVERYBODY),
                        piece(door, PieceKind.TEXT, "Para ti", only(LUCIA.account()))));

        assertThat(page.seenBy(LUCIA).orElseThrow().pieces())
                .extracting(SeenPiece::aside)
                .containsExactly(false, true);
        assertThat(open(scene("Solo ella").shownTo(only(LUCIA.account())), List.of())
                        .seenBy(LUCIA)
                        .orElseThrow()
                        .cover()
                        .aside())
                .isTrue();
    }

    @ParameterizedTest
    @EnumSource(mode = Mode.EXCLUDE, names = "ENCOUNTER")
    void aPlayerNeverGetsWhatIsBackstage(PageKind kind) {
        var page = alias(page(kind, "El nombre de verdad"), "El otro nombre").shownTo(EVERYBODY);
        var pieces = Stream.of(PieceKind.values())
                .filter(it -> it != PieceKind.LINK)
                .map(it -> piece(page, it, "Algo", it.canBeShown() ? EVERYBODY : Readers.NOBODY))
                .toList();

        var seen = open(page, pieces).seenBy(JON).orElseThrow();

        assertThat(seen.cover().backstage()).isEmpty();
        assertThat(seen.cover().title()).isEqualTo("El otro nombre");
        assertThat(seen.pieces()).allSatisfy(piece -> {
            assertThat(piece.backstage()).isEmpty();
            assertThat(piece.kind()).isNotIn(PieceKind.NOTE, PieceKind.TASK);
        });
        assertThat(seen.toString()).doesNotContain("El nombre de verdad");
        assertThat(open(page, pieces).seenBy(DM).orElseThrow().cover().title()).isEqualTo("El nombre de verdad");
    }

    @Test
    void aLinkToAPageThatAPlayerDoesNotKnowIsNotThere() {
        var door = scene("La puerta del faro").shownTo(EVERYBODY);
        var elvira = page(PageKind.PERSON, "Elvira");
        var pieces = List.of(link(door, elvira, EVERYBODY));

        assertThat(open(door, pieces, elvira).seenBy(JON).orElseThrow().pieces())
                .isEmpty();
        assertThat(open(door, pieces, elvira.shownTo(EVERYBODY))
                        .seenBy(JON)
                        .orElseThrow()
                        .pieces())
                .hasSize(1);
        assertThat(open(door, pieces, elvira).seenBy(DM).orElseThrow().pieces()).hasSize(1);
    }

    @Test
    void aMentionOfAPageThatAPlayerDoesNotKnowIsOnlyAWord() {
        var door = scene("La puerta del faro").shownTo(EVERYBODY);
        var elvira = page(PageKind.PERSON, "Elvira");
        var pieces = List.of(piece(door, PieceKind.TEXT, "Es [Elvira](page:" + elvira.id() + ")", EVERYBODY));

        assertThat(textsFor(JON, open(door, pieces, elvira))).containsExactly("Es Elvira");
        assertThat(textsFor(LUCIA, open(door, pieces, elvira.shownTo(only(LUCIA.account())))))
                .containsExactly("Es [Elvira](page:" + elvira.id() + ")");
        assertThat(textsFor(DM, open(door, pieces, elvira))).containsExactly("Es [Elvira](page:" + elvira.id() + ")");
    }

    @Test
    void thePageWhereItIsOnlyComesOutIfItIsKnown() {
        var chapter = page(PageKind.CHAPTER, "La traición de Elvira");
        var door = scene("La puerta").in(Optional.of(chapter.id()), 0).shownTo(EVERYBODY);

        assertThat(open(door, List.of(), chapter)
                        .seenBy(JON)
                        .orElseThrow()
                        .cover()
                        .parent())
                .isEmpty();
        assertThat(open(door, List.of(), chapter.shownTo(EVERYBODY))
                        .seenBy(JON)
                        .orElseThrow()
                        .cover()
                        .parent())
                .contains(chapter.id());
    }

    @Test
    void thereAreNoGapsBetweenThePagesThatAPlayerKnows() {
        var first = scene("Primera").shownTo(EVERYBODY);
        var hidden = scene("Escondida");
        var last = scene("Última").shownTo(EVERYBODY);
        var page = new OpenPage(last, List.of(), Set.of(), List.of(first, hidden, last), new Shown(Map.of()));

        assertThat(page.seenBy(DM).orElseThrow().after()).contains(hidden.id());
        assertThat(page.seenBy(JON).orElseThrow().after()).contains(first.id());
    }

    @Test
    void whoeverDoesNotKnowTheChaptersStillGetsTheScenesInOrder() {
        var chapters = List.of(page(PageKind.CHAPTER, "Uno"), page(PageKind.CHAPTER, "Dos"));
        var one = scene("Primera").in(Optional.of(chapters.get(0).id()), 0).shownTo(EVERYBODY);
        var two = scene("Segunda").in(Optional.of(chapters.get(1).id()), 0).shownTo(EVERYBODY);
        var hidden = new Shown(Map.of());
        var known = new Shown(Map.of(chapters.get(1).id(), EVERYBODY));

        assertThat(new OpenPage(two, List.of(), Set.of(), List.of(one, two), hidden)
                        .seenBy(JON)
                        .orElseThrow()
                        .after())
                .contains(one.id());
        assertThat(new OpenPage(two, List.of(), Set.of(), List.of(one, two), known)
                        .seenBy(JON)
                        .orElseThrow()
                        .after())
                .isEmpty();
        assertThat(new OpenPage(two, List.of(), Set.of(), List.of(one, two), hidden)
                        .seenBy(DM)
                        .orElseThrow()
                        .after())
                .isEmpty();
    }

    @Test
    void thatSomethingIsADraftIsAMatterOfTheDm() {
        var door = scene("La puerta").shownTo(EVERYBODY);
        var quest = page(PageKind.QUEST, "Que alumbre al mar").shownTo(EVERYBODY);

        assertThat(open(door, List.of()).seenBy(DM).orElseThrow().cover().status())
                .contains(PageStatus.DRAFT);
        assertThat(open(door, List.of()).seenBy(JON).orElseThrow().cover().status())
                .isEmpty();
        assertThat(open(quest, List.of()).seenBy(JON).orElseThrow().cover().status())
                .contains(PageStatus.OPEN);
    }

    @Test
    void aPlayerOnlyCountsTheGoalsThatTheyKnow() {
        var quest = page(PageKind.QUEST, "Que alumbre al mar").shownTo(EVERYBODY);
        var page = open(
                quest,
                List.of(
                        piece(quest, PieceKind.GOAL, "", EVERYBODY).done(true),
                        piece(quest, PieceKind.GOAL, "", EVERYBODY),
                        piece(quest, PieceKind.GOAL, "", Readers.NOBODY),
                        piece(quest, PieceKind.TASK, "", Readers.NOBODY)));

        var forJon = page.seenBy(JON).orElseThrow().cover();
        assertThat(forJon.done()).isEqualTo(1);
        assertThat(forJon.steps()).isEqualTo(2);
        assertThat(page.seenBy(DM).orElseThrow().cover().steps()).isEqualTo(4);
    }

    @Test
    void nobodyFindsOutAboutAChangeThatTheyCannotSee() {
        var door = scene("La puerta").shownTo(EVERYBODY);
        var note = piece(door, PieceKind.NOTE, "Uno", Readers.NOBODY);
        var before = open(door, List.of(note));
        var after = open(door, List.of(note.written(new Content("", "", new MarkedText("Dos")))));
        var event = new PageChanged(Optional.of(before), Optional.of(after));

        assertThat(event.seenBy(JON)).isEmpty();
        assertThat(event.seenBy(DM)).isPresent();
    }

    @Test
    void whatIsTakenBackGoesAway() {
        var before = open(scene("La puerta").shownTo(EVERYBODY), List.of());
        var after = open(before.page().shownTo(only(LUCIA.account())), List.of());
        var event = new PageChanged(Optional.of(before), Optional.of(after));

        assertThat(event.seenBy(JON)).contains(new PageGone(before.id()));
        assertThat(event.seenBy(LUCIA)).containsInstanceOf(PageSeen.class);
        assertThat(new PageChanged(Optional.of(after), Optional.empty()).seenBy(JON))
                .isEmpty();
    }

    @Test
    void theStageDoesNotSayThatThereIsSomethingUnknownOnIt() {
        var door = scene("La puerta");
        var empty = Stage.empty(Pages.CAMPAIGN);
        var hidden = new Shown(Map.of(door.id(), Readers.NOBODY));
        var event = new StageChanged(empty, hidden, empty.playing(Optional.of(door.id())), hidden);

        assertThat(event.seenBy(JON)).isEmpty();
        assertThat(event.seenBy(DM)).isPresent();
    }
}
