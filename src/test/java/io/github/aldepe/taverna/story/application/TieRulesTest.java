package io.github.aldepe.taverna.story.application;

import static io.github.aldepe.taverna.archive.NoTrash.NO_TRASH;
import static io.github.aldepe.taverna.story.application.WritingDesk.DM;
import static io.github.aldepe.taverna.story.application.WritingDesk.JON;
import static io.github.aldepe.taverna.story.application.WritingDesk.LUCIA;
import static io.github.aldepe.taverna.story.application.WritingDesk.STRANGER;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.shared.CreatureId;
import io.github.aldepe.taverna.shared.PageId;
import io.github.aldepe.taverna.shared.Reason;
import io.github.aldepe.taverna.shared.RefusedException;
import io.github.aldepe.taverna.story.application.WritePieces.NewPiece;
import io.github.aldepe.taverna.story.application.WriteTies.Writing;
import io.github.aldepe.taverna.story.application.WritingDesk.Others;
import io.github.aldepe.taverna.story.domain.Content;
import io.github.aldepe.taverna.story.domain.MarkedText;
import io.github.aldepe.taverna.story.domain.Mention;
import io.github.aldepe.taverna.story.domain.PageKind;
import io.github.aldepe.taverna.story.domain.PieceId;
import io.github.aldepe.taverna.story.domain.PieceKind;
import io.github.aldepe.taverna.story.domain.SeenTie;
import io.github.aldepe.taverna.story.domain.StoryNews.TieGone;
import io.github.aldepe.taverna.story.domain.StoryNews.TieSeen;
import io.github.aldepe.taverna.story.domain.StoryProblem;
import io.github.aldepe.taverna.story.domain.TieEnd;
import io.github.aldepe.taverna.story.domain.TieEnd.AtCharacter;
import io.github.aldepe.taverna.story.domain.TieEnd.AtPage;
import io.github.aldepe.taverna.story.domain.TieId;
import io.github.aldepe.taverna.story.domain.TieKind;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.Test;

/** Elvira is the daughter of Brais, and nobody but the DM knows it. */
class TieRulesTest {

    private static final Writing FATHER = new Writing(TieKind.FAMILY, "es el padre de", "es hija de", false, Set.of());

    private final WritingDesk desk = new WritingDesk();
    private final CampaignId campaign = desk.campaign;
    private final ShowPage showPage = new ShowPage(desk.scribe, desk.curtain);
    private final WriteTies writeTies = new WriteTies(
            desk.scribe,
            desk.curtain,
            desk.pages,
            desk.stages,
            desk.ties,
            desk.characters.figures,
            desk.told::add,
            NO_TRASH);
    private final ReadTies readTies = new ReadTies(desk.scribe, desk.pages, desk.pieces, desk.ties);

    private final PageId brais = person("Brais");
    private final PageId elvira = person("Elvira");
    private final CreatureId aldric = desk.characters.of(JON, "Sir Aldric");

    private PageId person(String name) {
        var id = new PageId(UUID.randomUUID());
        new AddPage(desk.scribe, desk.pages).execute(campaign, DM, id, PageKind.PERSON, name, Optional.empty());
        return id;
    }

    private void show(PageId page) {
        showPage.execute(campaign, DM, page, true, Set.of());
    }

    private TieId tie(AccountId who, TieEnd from, TieEnd to, Writing what) {
        var id = new TieId(UUID.randomUUID());
        writeTies.add(campaign, who, id, from, to, what);
        return id;
    }

    private static TieEnd at(PageId page) {
        return new AtPage(page);
    }

    private static TieEnd at(CreatureId character) {
        return new AtCharacter(character);
    }

    private static Writing friends(boolean everybody, AccountId... some) {
        return new Writing(TieKind.FRIENDSHIP, "le debe la vida a", "", everybody, Set.of(some));
    }

    private List<TieId> seenBy(AccountId who) {
        return readTies.execute(campaign, who).ties().stream().map(SeenTie::id).toList();
    }

    private static void refuses(Reason reason, ThrowingCallable what) {
        assertThatThrownBy(what)
                .isInstanceOfSatisfying(
                        RefusedException.class,
                        refusal -> assertThat(refusal.reason()).isEqualTo(reason));
    }

    @Test
    void aPlayerNeedsToKnowBothEndsAndTheTieItself() {
        var secret = tie(DM, at(brais), at(elvira), FATHER);
        var known = tie(DM, at(brais), at(elvira), new Writing(TieKind.STORY, "le trae pescado a", "", true, Set.of()));
        assertThat(seenBy(DM)).containsExactly(secret, known);
        assertThat(seenBy(JON)).isEmpty();

        show(brais);
        assertThat(seenBy(JON)).as("it would say that there is somebody else").isEmpty();
        show(elvira);
        assertThat(seenBy(JON)).containsExactly(known);

        writeTies.change(
                campaign, DM, secret, new Writing(TieKind.FAMILY, "es el padre de", "", false, Set.of(JON)), 0);
        assertThat(seenBy(JON)).containsExactly(secret, known);
        assertThat(seenBy(LUCIA)).containsExactly(known);
        var seen = readTies.execute(campaign, JON).ties().getFirst();
        assertThat(seen.aside()).as("the others do not know it").isTrue();
        assertThat(seen.backstage()).as("only the DM knows who else does").isEmpty();
    }

    @Test
    void eachPlayerWritesAboutTheirCharacter() {
        show(brais);

        var mine = tie(JON, at(aldric), at(brais), friends(false));

        assertThat(seenBy(JON)).containsExactly(mine);
        assertThat(seenBy(DM)).as("nothing is hidden from the DM").containsExactly(mine);
        assertThat(seenBy(LUCIA)).isEmpty();
        writeTies.change(campaign, JON, mine, friends(true), 0);
        assertThat(seenBy(LUCIA)).containsExactly(mine);
        assertThat(readTies.execute(campaign, JON).ties().getFirst().backstage())
                .as("to be able to change it")
                .isPresent();

        refuses(StoryProblem.NOT_YOUR_TIE, () -> tie(LUCIA, at(aldric), at(brais), friends(true)));
        refuses(StoryProblem.NOT_YOUR_TIE, () -> writeTies.change(campaign, LUCIA, mine, friends(true), 1));
        refuses(StoryProblem.NOT_YOUR_TIE, () -> writeTies.delete(campaign, LUCIA, mine));
        refuses(StoryProblem.PAGE_NOT_FOUND, () -> tie(JON, at(aldric), at(elvira), friends(true)));
        refuses(StoryProblem.NOT_YOUR_TIE, () -> tie(JON, at(brais), at(brais), friends(true)));
        refuses(Others.NOT_FOUND, () -> tie(STRANGER, at(aldric), at(brais), friends(true)));
        refuses(Others.NOT_FOUND, () -> seenBy(STRANGER));
    }

    @Test
    void thatTheDmHasShownItToSomebodyIsNotLostWhenItsAuthorChangesIt() {
        var mine = tie(JON, at(aldric), at(desk.characters.of(LUCIA, "Lía")), friends(false));
        writeTies.change(campaign, DM, mine, friends(false, LUCIA), 0);

        writeTies.change(campaign, JON, mine, friends(false), 1);

        assertThat(seenBy(LUCIA)).containsExactly(mine);
        refuses(StoryProblem.READER_NOT_FOUND, () -> writeTies.change(campaign, DM, mine, friends(false, STRANGER), 2));
    }

    @Test
    void eachOneOnlyHearsAboutWhatTheyCanSee() {
        show(brais);
        show(elvira);
        desk.told.clear();

        var tie = tie(DM, at(brais), at(elvira), FATHER);
        writeTies.change(campaign, DM, tie, new Writing(TieKind.FAMILY, "la cuida", "", false, Set.of()), 0);
        assertThat(desk.heardBy(JON)).isEmpty();
        assertThat(desk.heardBy(DM)).hasSize(2).allMatch(TieSeen.class::isInstance);

        desk.told.clear();
        writeTies.change(campaign, DM, tie, new Writing(TieKind.FAMILY, "la cuida", "", false, Set.of(JON)), 1);
        writeTies.change(campaign, DM, tie, FATHER, 2);
        writeTies.delete(campaign, DM, tie);

        assertThat(desk.heardBy(JON)).hasSize(2).last().isEqualTo(new TieGone(tie));
        assertThat(desk.heardBy(LUCIA)).isEmpty();
        assertThat(desk.heardBy(DM)).hasSize(3).last().isEqualTo(new TieGone(tie));
    }

    @Test
    void nobodyUndoesWhatTheyHaveNotSeen() {
        var tie = tie(DM, at(brais), at(elvira), FATHER);
        writeTies.change(campaign, DM, tie, FATHER, 0);

        refuses(StoryProblem.TIE_CHANGED, () -> writeTies.change(campaign, DM, tie, FATHER, 0));
        writeTies.add(campaign, DM, tie, at(elvira), at(brais), friends(true));
        assertThat(readTies.execute(campaign, DM).ties()).as("sending it twice").hasSize(1);
        refuses(StoryProblem.TIE_NOT_FOUND, () -> writeTies.delete(campaign, JON, tie));
        refuses(StoryProblem.TIE_NOT_FOUND, () -> writeTies.delete(campaign, DM, new TieId(UUID.randomUUID())));
    }

    @Test
    void whatIsNotATieIsRefused() {
        refuses(StoryProblem.TIE_NOT_VALID, () -> tie(DM, at(brais), at(brais), FATHER));
        refuses(
                StoryProblem.TIE_NOT_VALID,
                () -> tie(DM, at(brais), at(elvira), new Writing(TieKind.STORY, " ", "", true, Set.of())));
        refuses(
                StoryProblem.TIE_NOT_VALID,
                () -> tie(DM, at(brais), at(elvira), new Writing(TieKind.STORY, "a".repeat(61), "", true, Set.of())));
        refuses(
                StoryProblem.TIE_END_NOT_FOUND,
                () -> tie(DM, at(brais), at(new CreatureId(UUID.randomUUID())), FATHER));
    }

    private void write(PageId page, PieceKind kind, String text, boolean shown, PageId... link) {
        var id = new PieceId(UUID.randomUUID());
        new WritePieces(desk.scribe, desk.pages, desk.pieces, desk.images, NO_TRASH)
                .add(
                        campaign,
                        DM,
                        page,
                        new NewPiece(
                                id,
                                kind,
                                new Content("", "", new MarkedText(text)),
                                Optional.ofNullable(link.length > 0 ? link[0] : null)));
        if (shown) {
            new ShowPiece(desk.scribe, desk.curtain, desk.pages, desk.pieces)
                    .execute(campaign, DM, page, id, true, Set.of());
        }
    }

    @Test
    void whereAPageComesOutIsKnownOnlyToWhoCanReadIt() {
        var sailor = person("Un marinero");
        show(brais);
        show(elvira);
        write(brais, PieceKind.TEXT, "Se parece a [Elvira](page:" + elvira + ")", true);
        write(brais, PieceKind.NOTE, "Lo mató [un marinero](page:" + sailor + ")", false);
        write(elvira, PieceKind.SECRET, "Es hija de [Brais](page:" + brais + ")", false);
        write(elvira, PieceKind.LINK, "", false, sailor);
        write(elvira, PieceKind.TEXT, "Ya no está [ese](page:" + UUID.randomUUID() + ")", true);

        assertThat(readTies.execute(campaign, JON).mentions()).containsExactly(new Mention(brais, elvira));
        assertThat(readTies.execute(campaign, DM).mentions())
                .containsExactlyInAnyOrder(
                        new Mention(brais, elvira),
                        new Mention(brais, sailor),
                        new Mention(elvira, brais),
                        new Mention(elvira, sailor));
    }
}
