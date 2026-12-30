package io.github.aldepe.taverna.story.application;

import static io.github.aldepe.taverna.story.application.WritingDesk.DM;
import static io.github.aldepe.taverna.story.application.WritingDesk.JON;
import static io.github.aldepe.taverna.story.application.WritingDesk.LUCIA;
import static io.github.aldepe.taverna.story.application.WritingDesk.STRANGER;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.github.aldepe.taverna.catalogue.Catalogue.Kind;
import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.EntryId;
import io.github.aldepe.taverna.shared.ImageId;
import io.github.aldepe.taverna.shared.MapId;
import io.github.aldepe.taverna.shared.PageId;
import io.github.aldepe.taverna.shared.Reason;
import io.github.aldepe.taverna.shared.RefusedException;
import io.github.aldepe.taverna.story.application.WritingDesk.Others;
import io.github.aldepe.taverna.story.domain.Content;
import io.github.aldepe.taverna.story.domain.Page;
import io.github.aldepe.taverna.story.domain.PageKind;
import io.github.aldepe.taverna.story.domain.PageStatus;
import io.github.aldepe.taverna.story.domain.Pages;
import io.github.aldepe.taverna.story.domain.Piece;
import io.github.aldepe.taverna.story.domain.PieceId;
import io.github.aldepe.taverna.story.domain.PieceKind;
import io.github.aldepe.taverna.story.domain.Readers;
import io.github.aldepe.taverna.story.domain.SeenCover;
import io.github.aldepe.taverna.story.domain.StoryNews.PageSeen;
import io.github.aldepe.taverna.story.domain.StoryProblem;
import io.github.aldepe.taverna.story.domain.Subject;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.Test;

/** What the DM takes out of the catalogue for the players to see. */
class ShownEntriesTest {

    private final WritingDesk desk = new WritingDesk();
    private final EntryId fireball = desk.entries.add(Kind.SPELL, "Bola de fuego");
    private final EntryId goblin = desk.entries.add(Kind.MONSTER, "Goblin");

    private PageId show(AccountId who, EntryId entry, AccountId... some) {
        return new ShowEntry(desk.scribe, desk.curtain, desk.pages, desk.entries, desk.images, desk.told::add)
                .execute(desk.campaign, who, new PageId(UUID.randomUUID()), entry, some.length == 0, Set.of(some));
    }

    private Page page(PageId id) {
        return desk.pages.find(desk.campaign, id).orElseThrow();
    }

    private Page add(PageKind kind, String title) {
        var id = new PageId(UUID.randomUUID());
        new AddPage(desk.scribe, desk.pages).execute(desk.campaign, DM, id, kind, title, Optional.empty());
        return page(id);
    }

    /** The covers that this person has got since the last time, and whether each one was new for them. */
    private List<PageSeen> pagesHeardBy(AccountId who) {
        return desk.heardBy(who).stream()
                .filter(PageSeen.class::isInstance)
                .map(PageSeen.class::cast)
                .toList();
    }

    private SeenCover coverHeardBy(AccountId who) {
        return pagesHeardBy(who).getLast().page().cover();
    }

    private static void refused(ThrowingCallable action, Reason reason) {
        assertThatThrownBy(action)
                .isInstanceOfSatisfying(
                        RefusedException.class,
                        refused -> assertThat(refused.reason()).isEqualTo(reason));
    }

    @Test
    void aSpellStaysInTheDiaryAndLeadsToItsSheet() {
        var page = page(show(DM, fireball));

        assertThat(page.kind()).isEqualTo(PageKind.LORE);
        assertThat(page.readers().everybody()).isTrue();
        assertThat(pagesHeardBy(JON)).singleElement().satisfies(seen -> {
            assertThat(seen.isNew()).isTrue();
            assertThat(seen.page().cover().title()).isEqualTo("Bola de fuego");
            assertThat(seen.page().cover().entry()).contains(fireball);
        });
    }

    @Test
    void ofAMonsterThePlayersOnlyGetItsNameAndItsMedal() {
        var page = page(show(DM, goblin));

        assertThat(page.kind()).isEqualTo(PageKind.CREATURE);
        assertThat(coverHeardBy(JON).title()).isEqualTo("Goblin");
        assertThat(coverHeardBy(JON).emblem()).isPresent();
        assertThat(coverHeardBy(JON).entry()).as("where its numbers are").isEmpty();
        assertThat(coverHeardBy(DM).entry()).contains(goblin);
    }

    @Test
    void theFaceOfAnOwnMonsterIsCopiedToTheCampaign() {
        var face = ImageId.random();
        var mine = desk.entries.add(Kind.MONSTER, "Goblin tuerto", Optional.of(face));

        assertThat(page(show(DM, mine)).picture()).contains(desk.images.copies.get(face));
    }

    @Test
    void theSameSpellIsOnlyOnePageAndComesOutAgain() {
        var first = show(DM, fireball);
        desk.told.clear();

        assertThat(show(DM, fireball)).isEqualTo(first);

        assertThat(desk.pages.in(desk.campaign)).hasSize(1);
        assertThat(pagesHeardBy(JON))
                .singleElement()
                .satisfies(seen -> assertThat(seen.isNew()).isTrue());
        assertThat(desk.heardBy(DM)).isEmpty();
    }

    @Test
    void itCanBeOnlyForOneOfThem() {
        var id = show(DM, fireball, JON);
        assertThat(desk.heardBy(LUCIA)).isEmpty();
        assertThat(coverHeardBy(JON).aside()).isTrue();
        desk.told.clear();

        // Jon already knew it, so only Lucía finds out.
        show(DM, fireball, LUCIA);
        assertThat(pagesHeardBy(LUCIA)).hasSize(1);
        assertThat(page(id).readers().some()).containsExactlyInAnyOrder(JON, LUCIA);
        desk.told.clear();

        show(DM, fireball, JON);
        assertThat(pagesHeardBy(JON)).hasSize(1);
        assertThat(desk.heardBy(LUCIA)).isEmpty();
    }

    @Test
    void onlyTheDmTakesThingsOutOfTheCatalogue() {
        refused(() -> show(JON, fireball), Others.ONLY_THE_DM);
        refused(() -> show(STRANGER, fireball), Others.NOT_FOUND);
        refused(() -> show(DM, new EntryId(UUID.randomUUID())), Others.NOT_FOUND);
        refused(() -> show(DM, fireball, STRANGER), StoryProblem.READER_NOT_FOUND);
        assertThat(desk.pages.in(desk.campaign)).isEmpty();
    }

    @Test
    void nobodyBeginsAMonsterFromNothing() {
        refused(() -> add(PageKind.CREATURE, "Goblin"), StoryProblem.PAGE_NOT_VALID);
    }

    @Test
    void anEncounterIsNeverShown() {
        var ambush = add(PageKind.ENCOUNTER, "Emboscada en el muelle");

        assertThat(ambush.cover().status()).contains(PageStatus.DRAFT);
        refused(
                () -> new ShowPage(desk.scribe, desk.curtain).execute(desk.campaign, DM, ambush.id(), true, Set.of()),
                StoryProblem.NEVER_SHOWN);
        assertThat(desk.heardBy(JON)).isEmpty();

        // Not even through a scene that leads to it.
        var pier = add(PageKind.SCENE, "El muelle");
        var link = new Piece(
                new PieceId(UUID.randomUUID()),
                pier.id(),
                PieceKind.LINK,
                Content.EMPTY,
                Optional.of(ambush.id()),
                Optional.empty(),
                false,
                Readers.NOBODY,
                0,
                0);
        desk.pieces.add(link);
        refused(
                () -> new ShowPiece(desk.scribe, desk.curtain, desk.pages, desk.pieces)
                        .execute(desk.campaign, DM, pier.id(), link.id(), true, Set.of()),
                StoryProblem.NEVER_SHOWN);
        assertThat(desk.heardBy(JON)).isEmpty();
    }

    @Test
    void anEncounterHasAMap() {
        var ambush = add(PageKind.ENCOUNTER, "Emboscada en el muelle");
        var map = new MapId(UUID.randomUUID());

        assertThat(Pages.withMap(ambush, map).cover().map()).contains(map);
        refused(() -> Pages.withMap(add(PageKind.PERSON, "Elvira"), map), StoryProblem.PAGE_NOT_VALID);
    }

    @Test
    void howSomebodyFightsIsASecret() {
        var elvira = add(PageKind.PERSON, "Elvira");
        new ShowPage(desk.scribe, desk.curtain).execute(desk.campaign, DM, elvira.id(), true, Set.of());
        desk.told.clear();
        var choose = new ChooseSheet(desk.scribe, desk.pages, desk.entries);

        choose.execute(desk.campaign, DM, elvira.id(), Optional.of(goblin));

        assertThat(page(elvira.id()).subject().flatMap(Subject::entry)).contains(goblin);
        assertThat(coverHeardBy(DM).entry()).contains(goblin);
        assertThat(desk.heardBy(JON)).isEmpty();

        choose.execute(desk.campaign, DM, elvira.id(), Optional.empty());
        assertThat(page(elvira.id()).subject()).isEmpty();

        var pier = add(PageKind.SCENE, "El muelle");
        refused(() -> choose.execute(desk.campaign, DM, pier.id(), Optional.of(goblin)), StoryProblem.PAGE_NOT_VALID);
        refused(() -> choose.execute(desk.campaign, DM, elvira.id(), Optional.of(fireball)), Others.NOT_FOUND);
        refused(() -> choose.execute(desk.campaign, JON, elvira.id(), Optional.of(goblin)), Others.ONLY_THE_DM);
    }
}
