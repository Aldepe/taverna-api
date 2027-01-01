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
import io.github.aldepe.taverna.shared.ImageId;
import io.github.aldepe.taverna.shared.PageId;
import io.github.aldepe.taverna.shared.Reason;
import io.github.aldepe.taverna.shared.RefusedException;
import io.github.aldepe.taverna.story.application.WriteNotes.Writing;
import io.github.aldepe.taverna.story.application.WritePieces.NewPiece;
import io.github.aldepe.taverna.story.application.WritingDesk.Others;
import io.github.aldepe.taverna.story.domain.Content;
import io.github.aldepe.taverna.story.domain.MarkedText;
import io.github.aldepe.taverna.story.domain.NoteId;
import io.github.aldepe.taverna.story.domain.Page;
import io.github.aldepe.taverna.story.domain.PageKind;
import io.github.aldepe.taverna.story.domain.PageStatus;
import io.github.aldepe.taverna.story.domain.Piece;
import io.github.aldepe.taverna.story.domain.PieceId;
import io.github.aldepe.taverna.story.domain.PieceKind;
import io.github.aldepe.taverna.story.domain.SeenCover;
import io.github.aldepe.taverna.story.domain.SeenPiece;
import io.github.aldepe.taverna.story.domain.StoryNews.NoteGone;
import io.github.aldepe.taverna.story.domain.StoryNews.NoteSeen;
import io.github.aldepe.taverna.story.domain.StoryNews.PageGone;
import io.github.aldepe.taverna.story.domain.StoryNews.PageSeen;
import io.github.aldepe.taverna.story.domain.StoryNews.StageSeen;
import io.github.aldepe.taverna.story.domain.StoryProblem;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.IntStream;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.Test;

class StoryRulesTest {

    private static final byte[] PICTURE = {};

    private final WritingDesk desk = new WritingDesk();
    private final CampaignId campaign = desk.campaign;
    private final AddPage addPage = new AddPage(desk.scribe, desk.pages);
    private final EditPage editPage = new EditPage(desk.scribe, desk.pages, (where, map) -> {
        throw new RefusedException(Others.NOT_FOUND);
    });
    private final MovePage movePage = new MovePage(desk.scribe, desk.pages);
    private final DeletePage deletePage = new DeletePage(desk.scribe, desk.pages, desk.pieces, desk.images, NO_TRASH);
    private final ShowPage showPage = new ShowPage(desk.scribe, desk.curtain);
    private final ChangePicture changePicture = new ChangePicture(desk.scribe, desk.pages, desk.images);
    private final WritePieces writePieces =
            new WritePieces(desk.scribe, desk.pages, desk.pieces, desk.images, NO_TRASH);
    private final ShowPiece showPiece = new ShowPiece(desk.scribe, desk.curtain, desk.pages, desk.pieces);
    private final SetTheStage setTheStage = new SetTheStage(desk.scribe, desk.curtain, desk.pieces);
    private final PlaySession playSession =
            new PlaySession(desk.scribe, desk.curtain, desk.seats, desk.pages, desk.stages, desk.listeners);
    private final WriteNotes writeNotes =
            new WriteNotes(desk.scribe, desk.pages, desk.stages, desk.notes, desk.told::add, NO_TRASH);
    private final ReadStory readStory = new ReadStory(desk.scribe, desk.pages, desk.pieces, desk.stages);
    private final ReadPage readPage = new ReadPage(desk.scribe, desk.pages, desk.pieces);

    private static void refuses(Reason reason, ThrowingCallable what) {
        assertThatThrownBy(what)
                .isInstanceOfSatisfying(
                        RefusedException.class,
                        refusal -> assertThat(refusal.reason()).isEqualTo(reason));
    }

    private PageId page(PageKind kind, String title, PageId... parent) {
        var id = new PageId(UUID.randomUUID());
        addPage.execute(campaign, DM, id, kind, title, Optional.ofNullable(parent.length > 0 ? parent[0] : null));
        return id;
    }

    private PieceId piece(PageId page, PieceKind kind, String text, PageId... link) {
        var id = new PieceId(UUID.randomUUID());
        var content = new Content("", "", new MarkedText(text));
        writePieces.add(
                campaign,
                DM,
                page,
                new NewPiece(id, kind, content, Optional.ofNullable(link.length > 0 ? link[0] : null)));
        return id;
    }

    private void showToAll(PageId page, PieceId piece) {
        showPiece.execute(campaign, DM, page, piece, true, Set.of());
    }

    private List<String> titles(AccountId who, PageKind kind) {
        return readStory.execute(campaign, who).covers().stream()
                .filter(cover -> cover.kind() == kind)
                .map(SeenCover::title)
                .toList();
    }

    private List<String> texts(AccountId who, PageId page) {
        return readPage.execute(campaign, page, who).page().pieces().stream()
                .map(piece -> piece.text().value())
                .toList();
    }

    // Who can do it

    @Test
    void onlyTheDmWritesTheStory() {
        var scene = page(PageKind.SCENE, "La puerta");
        var text = piece(scene, PieceKind.TEXT, "Huele a sal");
        var cover = desk.pages.find(campaign, scene).orElseThrow().cover();
        List<ThrowingCallable> attempts = List.of(
                () -> addPage.execute(
                        campaign, JON, new PageId(UUID.randomUUID()), PageKind.SCENE, "Otra", Optional.empty()),
                () -> editPage.execute(campaign, JON, scene, cover, 0),
                () -> movePage.execute(campaign, JON, scene, Optional.empty(), Optional.empty()),
                () -> deletePage.execute(campaign, JON, scene),
                () -> showPage.execute(campaign, JON, scene, true, Set.of()),
                () -> changePicture.upload(campaign, JON, scene, PICTURE, PICTURE),
                () -> changePicture.remove(campaign, JON, scene),
                () -> writePieces.write(campaign, JON, scene, text, Content.EMPTY, 0),
                () -> writePieces.tick(campaign, JON, scene, text, true),
                () -> writePieces.move(campaign, JON, scene, text, Optional.empty()),
                () -> writePieces.delete(campaign, JON, scene, text),
                () -> showPiece.execute(campaign, JON, scene, text, true, Set.of()),
                () -> setTheStage.execute(campaign, JON, Optional.of(scene)),
                () -> playSession.begin(campaign, JON, scene),
                () -> playSession.end(campaign, JON));

        attempts.forEach(attempt -> refuses(Others.ONLY_THE_DM, attempt));
        refuses(Others.NOT_FOUND, () -> readStory.execute(campaign, STRANGER));
        refuses(Others.NOT_FOUND, () -> readPage.execute(campaign, scene, STRANGER));
        refuses(StoryProblem.PAGE_NOT_FOUND, () -> readPage.execute(campaign, scene, JON));
    }

    @Test
    void aPageOfAnotherCampaignIsNotThere() {
        var foreign = Page.begun(
                new PageId(UUID.randomUUID()), CampaignId.random(), PageKind.SCENE, "De otra", Optional.empty(), 0);
        desk.pages.add(foreign);
        var scene = page(PageKind.SCENE, "La puerta");

        refuses(StoryProblem.PAGE_NOT_FOUND, () -> readPage.execute(campaign, foreign.id(), DM));
        refuses(StoryProblem.PAGE_NOT_FOUND, () -> deletePage.execute(campaign, DM, foreign.id()));
        refuses(StoryProblem.PAGE_NOT_FOUND, () -> piece(scene, PieceKind.LINK, "", foreign.id()));
        refuses(StoryProblem.PAGE_NOT_FOUND, () -> setTheStage.execute(campaign, DM, Optional.of(foreign.id())));
    }

    // The order

    @Test
    void theNewPagesGoLastAndCanBeMoved() {
        var chapter = page(PageKind.CHAPTER, "El faro");
        var one = page(PageKind.SCENE, "Uno", chapter);
        var two = page(PageKind.SCENE, "Dos", chapter);
        var three = page(PageKind.SCENE, "Tres", chapter);
        assertThat(titles(DM, PageKind.SCENE)).containsExactly("Uno", "Dos", "Tres");

        movePage.execute(campaign, DM, three, Optional.of(chapter), Optional.empty());
        assertThat(titles(DM, PageKind.SCENE)).containsExactly("Tres", "Uno", "Dos");

        movePage.execute(campaign, DM, three, Optional.of(chapter), Optional.of(one));
        assertThat(titles(DM, PageKind.SCENE)).containsExactly("Uno", "Tres", "Dos");

        movePage.execute(campaign, DM, two, Optional.empty(), Optional.empty());
        assertThat(desk.pages.find(campaign, two).orElseThrow().parent()).isEmpty();
    }

    @Test
    void eachPageCanOnlyBeWhereItMakesSense() {
        var act = page(PageKind.ACT, "La luz");
        var chapter = page(PageKind.CHAPTER, "El faro", act);
        var region = page(PageKind.PLACE, "La costa");
        var town = page(PageKind.PLACE, "Cabo Hondo", region);

        refuses(StoryProblem.PAGE_NOT_VALID, () -> page(PageKind.SCENE, "Suelta", act));
        refuses(StoryProblem.PAGE_NOT_VALID, () -> page(PageKind.PERSON, "Elvira", chapter));
        refuses(
                StoryProblem.PAGE_NOT_VALID,
                () -> movePage.execute(campaign, DM, region, Optional.of(town), Optional.empty()));
        refuses(
                StoryProblem.PAGE_NOT_VALID,
                () -> movePage.execute(campaign, DM, region, Optional.of(region), Optional.empty()));
    }

    @Test
    void askingTwiceForTheSameIsTheSameAsOnce() {
        var scene = page(PageKind.SCENE, "La puerta");
        addPage.execute(campaign, DM, scene, PageKind.SCENE, "La puerta", Optional.empty());
        var text = piece(scene, PieceKind.TEXT, "Huele a sal");
        writePieces.add(campaign, DM, scene, new NewPiece(text, PieceKind.TEXT, Content.EMPTY, Optional.empty()));

        assertThat(titles(DM, PageKind.SCENE)).hasSize(1);
        assertThat(texts(DM, scene)).containsExactly("Huele a sal");
        refuses(
                StoryProblem.PIECE_NOT_VALID,
                () -> writePieces.add(
                        campaign,
                        DM,
                        page(PageKind.SCENE, "Otra"),
                        new NewPiece(text, PieceKind.TEXT, Content.EMPTY, Optional.empty())));
    }

    @Test
    void whoeverIsSecondDoesNotUndoWhatTheyHaveNotSeen() {
        var scene = page(PageKind.SCENE, "La puerta");
        var text = piece(scene, PieceKind.TEXT, "Uno");
        var cover = desk.pages.find(campaign, scene).orElseThrow().cover();
        editPage.execute(campaign, DM, scene, cover, 0);
        writePieces.write(campaign, DM, scene, text, new Content("", "", new MarkedText("Dos")), 0);

        refuses(StoryProblem.PAGE_CHANGED, () -> editPage.execute(campaign, DM, scene, cover, 0));
        refuses(StoryProblem.PIECE_CHANGED, () -> writePieces.write(campaign, DM, scene, text, Content.EMPTY, 0));
        assertThat(texts(DM, scene)).containsExactly("Dos");
    }

    @Test
    void whatWasInsideADeletedPageStays() {
        var act = page(PageKind.ACT, "La luz");
        var chapter = page(PageKind.CHAPTER, "El faro", act);
        var scene = page(PageKind.SCENE, "La puerta", chapter);
        var elvira = page(PageKind.PERSON, "Elvira");
        piece(scene, PieceKind.LINK, "", elvira);
        var picture = new PieceId(UUID.randomUUID());
        writePieces.addPicture(campaign, DM, chapter, picture, "", PICTURE, PICTURE);
        changePicture.upload(campaign, DM, chapter, PICTURE, PICTURE);

        deletePage.execute(campaign, DM, act);
        assertThat(desk.pages.find(campaign, chapter).orElseThrow().parent()).isEmpty();
        deletePage.execute(campaign, DM, chapter);
        assertThat(desk.pages.find(campaign, scene).orElseThrow().parent()).isEmpty();
        assertThat(desk.images.deleted).hasSize(2);

        deletePage.execute(campaign, DM, elvira);
        assertThat(readPage.execute(campaign, scene, DM).page().pieces()).isEmpty();
    }

    @Test
    void aPageHasALimit() {
        var scene = page(PageKind.SCENE, "La puerta");
        IntStream.range(0, WritePieces.MAX_PIECES).forEach(i -> piece(scene, PieceKind.NOTE, "" + i));

        refuses(StoryProblem.TOO_MANY_PIECES, () -> piece(scene, PieceKind.NOTE, "Una más"));
    }

    // Showing

    @Test
    void whatIsShownGetsToEverybodyAndNothingElse() {
        var scene = page(PageKind.SCENE, "La puerta");
        var text = piece(scene, PieceKind.TEXT, "Huele a sal");
        piece(scene, PieceKind.NOTE, "Percepción CD 13");
        assertThat(desk.heardBy(JON)).isEmpty();

        showToAll(scene, text);

        assertThat(desk.heardBy(JON))
                .singleElement()
                .isInstanceOfSatisfying(
                        PageSeen.class,
                        news -> assertThat(news.page().pieces())
                                .extracting(piece -> piece.text().value())
                                .containsExactly("Huele a sal"));
        assertThat(texts(JON, scene)).containsExactly("Huele a sal");
    }

    @Test
    void aSecretForOneIsASecretForTheOthers() {
        var scene = page(PageKind.SCENE, "La puerta");
        var secret = piece(scene, PieceKind.SECRET, "La llave la tienes tú");
        showPage.execute(campaign, DM, scene, true, Set.of());
        desk.told.clear();

        showPiece.execute(campaign, DM, scene, secret, false, Set.of(LUCIA));

        assertThat(desk.heardBy(LUCIA)).hasSize(1);
        assertThat(desk.heardBy(JON)).isEmpty();
        assertThat(texts(JON, scene)).isEmpty();
        assertThat(readPage.execute(campaign, scene, LUCIA).page().pieces())
                .singleElement()
                .extracting(SeenPiece::aside)
                .isEqualTo(true);
    }

    @Test
    void showingALinkAlsoShowsWhereItLeads() {
        var scene = page(PageKind.SCENE, "La puerta");
        var elvira = page(PageKind.PERSON, "Elvira");
        piece(elvira, PieceKind.TEXT, "Cuida el faro");
        var link = piece(scene, PieceKind.LINK, "", elvira);

        showToAll(scene, link);

        assertThat(titles(JON, PageKind.PERSON)).containsExactly("Elvira");
        assertThat(texts(JON, elvira)).isEmpty();
        // First who she is, and then that she is there.
        assertThat(desk.heardBy(JON))
                .extracting(news -> ((PageSeen) news).page().cover().id())
                .containsExactly(elvira, scene);
    }

    @Test
    void aDocumentIsShownWithWhatIsWrittenInIt() {
        var letter = page(PageKind.DOCUMENT, "El cuaderno");
        piece(letter, PieceKind.TEXT, "Noche primera");
        piece(letter, PieceKind.NOTE, "Es la letra de Elvira");
        piece(letter, PieceKind.SECRET, "Con tinta invisible: no bajéis");

        showPage.execute(campaign, DM, letter, true, Set.of());
        assertThat(texts(JON, letter)).containsExactly("Noche primera");

        piece(letter, PieceKind.TEXT, "Noche segunda");
        assertThat(texts(JON, letter)).containsExactly("Noche primera", "Noche segunda");

        showPage.execute(campaign, DM, letter, false, Set.of());
        refuses(StoryProblem.PAGE_NOT_FOUND, () -> readPage.execute(campaign, letter, JON));
    }

    @Test
    void whenSomebodyIsHiddenTheyAlsoLeaveTheScene() {
        var scene = page(PageKind.SCENE, "La puerta");
        var elvira = page(PageKind.PERSON, "Elvira");
        showToAll(scene, piece(scene, PieceKind.LINK, "", elvira));
        desk.told.clear();

        showPage.execute(campaign, DM, elvira, false, Set.of());

        assertThat(readPage.execute(campaign, scene, JON).page().pieces()).isEmpty();
        assertThat(desk.heardBy(JON)).hasSize(2).contains(new PageGone(elvira));
    }

    @Test
    void theNotesOfTheDmAreNeverShown() {
        var scene = page(PageKind.SCENE, "La puerta");
        var note = piece(scene, PieceKind.NOTE, "Percepción CD 13");

        refuses(StoryProblem.NEVER_SHOWN, () -> showToAll(scene, note));
        refuses(StoryProblem.NEVER_SHOWN, () -> showPiece.execute(campaign, DM, scene, note, false, Set.of(JON)));
    }

    @Test
    void somethingCanOnlyBeShownToAPlayerOfTheCampaign() {
        var scene = page(PageKind.SCENE, "La puerta");
        for (var wrong : List.of(STRANGER, DM)) {
            refuses(StoryProblem.READER_NOT_FOUND, () -> showPage.execute(campaign, DM, scene, false, Set.of(wrong)));
        }
    }

    @Test
    void aPageSaysWhereElseItComesOut() {
        var elvira = page(PageKind.PERSON, "Elvira");
        var door = page(PageKind.SCENE, "La puerta");
        var cave = page(PageKind.SCENE, "La cueva");
        showToAll(door, piece(door, PieceKind.LINK, "", elvira));
        piece(cave, PieceKind.NOTE, "Aquí muere [Elvira](page:" + elvira + ")");

        assertThat(readPage.execute(campaign, elvira, DM).mentionedIn()).containsExactlyInAnyOrder(door, cave);
        assertThat(readPage.execute(campaign, elvira, JON).mentionedIn()).containsExactly(door);
    }

    /** In what Jon knows of a page there can still be something hidden, and a page can be hidden again with what was shown. */
    @Test
    void aPageDoesNotSayWhereItIsGoingToComeOut() {
        var elvira = page(PageKind.PERSON, "Elvira");
        var door = page(PageKind.SCENE, "La puerta");
        var cave = page(PageKind.SCENE, "La cueva");
        showPage.execute(campaign, DM, elvira, true, Set.of());
        showToAll(door, piece(door, PieceKind.TEXT, "La puerta se abre"));
        piece(door, PieceKind.TEXT, "Detrás espera [Elvira](page:" + elvira + ")");
        showToAll(cave, piece(cave, PieceKind.TEXT, "Aquí muere [Elvira](page:" + elvira + ")"));
        showPage.execute(campaign, DM, cave, false, Set.of());

        assertThat(readPage.execute(campaign, elvira, DM).mentionedIn()).containsExactlyInAnyOrder(door, cave);
        assertThat(readPage.execute(campaign, elvira, JON).mentionedIn()).isEmpty();
    }

    @Test
    void aPersonHasTheFaceOfAToken() {
        var elvira = page(PageKind.PERSON, "Elvira");
        var face = ImageId.random();
        refuses(Others.NOT_FOUND, () -> changePicture.chooseFace(campaign, DM, elvira, face));
        desk.images.ofTokens.add(face);

        changePicture.chooseFace(campaign, DM, elvira, face);
        assertThat(desk.pages.find(campaign, elvira).orElseThrow().picture()).contains(face);
        changePicture.remove(campaign, DM, elvira);

        // The token still needs it.
        assertThat(desk.images.deleted).isEmpty();
        refuses(StoryProblem.PAGE_NOT_VALID, () -> changePicture.upload(campaign, DM, elvira, PICTURE, PICTURE));
        refuses(
                StoryProblem.PAGE_NOT_VALID,
                () -> changePicture.chooseFace(campaign, DM, page(PageKind.SCENE, "La puerta"), face));
    }

    // Playing

    @Test
    void aSceneOnTheScreenShowsItsTitleAndNothingElse() {
        var scene = page(PageKind.SCENE, "La puerta");
        piece(scene, PieceKind.TEXT, "Huele a sal");

        setTheStage.execute(campaign, DM, Optional.of(scene));

        assertThat(texts(JON, scene)).isEmpty();
        assertThat(readStory.execute(campaign, JON).stage().scene()).contains(scene);
        assertThat(desk.heardBy(JON)).hasSize(2).last().isInstanceOf(StageSeen.class);
        refuses(
                StoryProblem.NOT_A_SCENE,
                () -> setTheStage.execute(campaign, DM, Optional.of(page(PageKind.PERSON, "Elvira"))));

        new LeaveTheStage(desk.scribe, desk.stages).shown(campaign);
        assertThat(readStory.execute(campaign, JON).stage().scene()).isEmpty();
    }

    @Test
    void aSceneThatIsHiddenLeavesTheScreen() {
        var scene = page(PageKind.SCENE, "La puerta");
        setTheStage.execute(campaign, DM, Optional.of(scene));
        showPage.execute(campaign, DM, scene, false, Set.of());
        assertThat(readStory.execute(campaign, DM).stage().scene()).isEmpty();

        setTheStage.execute(campaign, DM, Optional.of(scene));
        deletePage.execute(campaign, DM, scene);
        assertThat(readStory.execute(campaign, DM).stage().scene()).isEmpty();
    }

    @Test
    void aSessionRemembersWhatWasPlayedAndWhoCame() {
        var session = page(PageKind.SESSION, "Sesión 4");
        var planned = page(PageKind.SCENE, "La puerta");
        var forgotten = page(PageKind.SCENE, "La cueva");
        var improvised = page(PageKind.SCENE, "La taberna");
        piece(session, PieceKind.LINK, "", planned);
        piece(session, PieceKind.LINK, "", forgotten);
        desk.here.addAll(Set.of(DM, JON));

        playSession.begin(campaign, DM, session);
        setTheStage.execute(campaign, DM, Optional.of(planned));
        setTheStage.execute(campaign, DM, Optional.of(improvised));
        setTheStage.execute(campaign, DM, Optional.of(planned));
        playSession.arrived(campaign, LUCIA);
        playSession.arrived(campaign, DM);

        var forJon = readPage.execute(campaign, session, JON).page();
        assertThat(forJon.guests()).containsExactlyInAnyOrder(JON, LUCIA);
        assertThat(forJon.pieces())
                .extracting(piece -> piece.link().orElseThrow())
                .containsExactly(planned, improvised);
        assertThat(readPage.execute(campaign, session, DM).page().pieces())
                .extracting(SeenPiece::done)
                .containsExactly(true, false, true);

        playSession.end(campaign, DM);
        assertThat(readStory.execute(campaign, DM).stage().session()).isEmpty();
        assertThat(readStory.execute(campaign, JON).stage().scene()).isEmpty();
        assertThat(readPage.execute(campaign, session, JON).page().cover().status())
                .contains(PageStatus.DONE);
        refuses(StoryProblem.NOT_A_SESSION, () -> playSession.begin(campaign, DM, planned));
    }

    @Test
    void outsideASessionNobodyIsWrittenDown() {
        playSession.arrived(campaign, LUCIA);
        setTheStage.execute(campaign, DM, Optional.of(page(PageKind.SCENE, "La puerta")));

        assertThat(desk.pieces.in(campaign, Set.of(PieceKind.LINK))).isEmpty();
    }

    // Notes

    @Test
    void theNotesOfAPlayerAreReadByThemAndByTheDm() {
        var note = new NoteId(UUID.randomUUID());
        writeNotes.add(campaign, JON, note, Optional.empty(), writing("La capitana miente", false));

        assertThat(notesOf(JON)).containsExactly("La capitana miente");
        assertThat(notesOf(DM)).containsExactly("La capitana miente");
        assertThat(notesOf(LUCIA)).isEmpty();
        assertThat(desk.heardBy(LUCIA)).isEmpty();
        assertThat(desk.heardBy(DM)).singleElement().isInstanceOf(NoteSeen.class);

        refuses(StoryProblem.NOTE_NOT_FOUND, () -> writeNotes.change(campaign, LUCIA, note, writing("Yo", false), 0));
        refuses(StoryProblem.NOT_YOUR_NOTE, () -> writeNotes.change(campaign, DM, note, writing("Yo", false), 0));
        refuses(StoryProblem.NOT_YOUR_NOTE, () -> writeNotes.delete(campaign, DM, note));
    }

    @Test
    void aSharedNoteIsOfEverybody() {
        var note = new NoteId(UUID.randomUUID());
        writeNotes.add(campaign, JON, note, Optional.empty(), writing("Pistas", true));

        writeNotes.change(campaign, LUCIA, note, writing("Pistas: la llave", true), 0);
        assertThat(notesOf(JON)).containsExactly("Pistas: la llave");
        refuses(
                StoryProblem.NOTE_CHANGED,
                () -> writeNotes.change(campaign, JON, note, writing("Pistas: el barco", true), 0));
        refuses(StoryProblem.NOT_YOUR_NOTE, () -> writeNotes.change(campaign, LUCIA, note, writing("Mía", false), 1));
        refuses(StoryProblem.NOT_YOUR_NOTE, () -> writeNotes.delete(campaign, LUCIA, note));

        desk.told.clear();
        writeNotes.change(campaign, JON, note, writing("Pistas: la llave", false), 1);
        assertThat(desk.heardBy(LUCIA)).containsExactly(new NoteGone(note));
        assertThat(notesOf(LUCIA)).isEmpty();
    }

    @Test
    void aNoteCanOnlyBeAboutAPageThatIsKnown() {
        var elvira = page(PageKind.PERSON, "Elvira");
        refuses(
                StoryProblem.PAGE_NOT_FOUND,
                () -> writeNotes.add(
                        campaign,
                        JON,
                        new NoteId(UUID.randomUUID()),
                        Optional.of(elvira),
                        writing("¿Quién es?", false)));

        showPage.execute(campaign, DM, elvira, false, Set.of(JON));
        writeNotes.add(campaign, JON, new NoteId(UUID.randomUUID()), Optional.of(elvira), writing("¿Quién es?", true));

        var list = new ListNotes(desk.scribe, desk.pages, desk.notes);
        assertThat(list.execute(campaign, JON).getFirst().page()).contains(elvira);
        assertThat(list.execute(campaign, LUCIA).getFirst().page()).isEmpty();
    }

    private static Writing writing(String text, boolean shared) {
        return new Writing("", new MarkedText(text), shared);
    }

    private List<String> notesOf(AccountId who) {
        return new ListNotes(desk.scribe, desk.pages, desk.notes)
                .execute(campaign, who).stream()
                        .map(note -> note.text().value())
                        .toList();
    }

    // Searching

    @Test
    void theWordsAreCleanBeforeAskingForThem() {
        List<List<String>> asked = new ArrayList<>();
        var search = new SearchStory(desk.scribe, (where, who, words) -> {
            asked.add(words);
            return List.of();
        });

        search.execute(campaign, JON, "  ¿el faro'; drop table page; -- & | ! :* ");
        search.execute(campaign, JON, "'':*&");
        search.execute(campaign, JON, "a b c d e f g h i j");

        assertThat(asked)
                .containsExactly(
                        List.of("el", "faro", "drop", "table", "page"),
                        List.of("a", "b", "c", "d", "e", "f", "g", "h"));
        refuses(Others.NOT_FOUND, () -> search.execute(campaign, STRANGER, "faro"));
        assertThat(new ListSecrets(desk.seats, desk.pieces).execute(campaign, DM))
                .isEmpty();
        refuses(Others.ONLY_THE_DM, () -> new ListSecrets(desk.seats, desk.pieces).execute(campaign, JON));
    }

    @Test
    void theReadersOfAPieceDoNotDisturbWhoeverIsWriting() {
        var scene = page(PageKind.SCENE, "La puerta");
        var text = piece(scene, PieceKind.TEXT, "Uno");
        showToAll(scene, text);
        writePieces.move(campaign, DM, scene, text, Optional.empty());

        assertThat(desk.pieces.of(scene))
                .singleElement()
                .extracting(Piece::version)
                .isEqualTo(0);
    }
}
