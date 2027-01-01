package io.github.aldepe.taverna.story;

import static io.github.aldepe.taverna.story.Stories.EVERYBODY;
import static io.github.aldepe.taverna.story.Stories.NOBODY;
import static io.github.aldepe.taverna.story.Stories.addLink;
import static io.github.aldepe.taverna.story.Stories.addPage;
import static io.github.aldepe.taverna.story.Stories.addPicture;
import static io.github.aldepe.taverna.story.Stories.addPiece;
import static io.github.aldepe.taverna.story.Stories.address;
import static io.github.aldepe.taverna.story.Stories.cover;
import static io.github.aldepe.taverna.story.Stories.note;
import static io.github.aldepe.taverna.story.Stories.page;
import static io.github.aldepe.taverna.story.Stories.play;
import static io.github.aldepe.taverna.story.Stories.present;
import static io.github.aldepe.taverna.story.Stories.scene;
import static io.github.aldepe.taverna.story.Stories.show;
import static io.github.aldepe.taverna.story.Stories.uploadPicture;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import io.github.aldepe.taverna.Browser;
import io.github.aldepe.taverna.Campaigns;
import io.github.aldepe.taverna.Campaigns.Table;
import io.github.aldepe.taverna.IntegrationTest;
import io.github.aldepe.taverna.People;
import io.github.aldepe.taverna.images.Pictures;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpMethod;
import org.springframework.jdbc.core.simple.JdbcClient;

@IntegrationTest
class StoryApiTest {

    @Autowired
    Campaigns campaigns;

    @Autowired
    People people;

    @Autowired
    JdbcClient database;

    @Value("${taverna.images-dir}")
    Path images;

    private Table table;
    private String campaign;
    private Browser dm;
    private Browser player;

    @BeforeEach
    void aCampaign() throws Exception {
        table = campaigns.withAPlayer();
        campaign = table.id();
        dm = table.dm();
        player = table.player();
    }

    private static String read(Browser who, String path, String what) throws Exception {
        var answer = who.get(path).andExpect(status().isOk()).andReturn();
        return JsonPath.read(answer.getResponse().getContentAsString(), what);
    }

    /** What this phase promises: a campaign is prepared and shown, and nothing private gets out. */
    @Test
    void aSceneFromTheDraftToTheDiary() throws Exception {
        var chapter = addPage(dm, campaign, "CHAPTER", "La traición de Elvira");
        var door = addPage(dm, campaign, "SCENE", "Donde murió Elvira", chapter);
        var elvira = addPage(dm, campaign, "PERSON", "Elvira, la farera");
        var aloud = addPiece(
                dm, campaign, door, "TEXT", "", "La puerta está **abierta**. La cuida [Elvira](page:" + elvira + ")");
        addPiece(dm, campaign, door, "NOTE", "", "Percepción CD 13: iba descalza");
        var secret = addPiece(dm, campaign, door, "SECRET", "Está muerta", "Desde la tercera noche");
        var link = addLink(dm, campaign, door, elvira);
        dm.put(page(campaign, door), scene("Donde murió Elvira", "La puerta del faro", 0))
                .andExpect(status().isNoContent());
        dm.put(page(campaign, elvira), cover("Elvira, la farera", "Una mujer empapada", 0))
                .andExpect(status().isNoContent());

        player.get(address(campaign) + "/story")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.dm").value(false))
                .andExpect(jsonPath("$.covers").value(empty()));
        player.get(page(campaign, door)).andExpect(status().isNotFound());

        present(dm, campaign, door).andExpect(status().isNoContent());
        show(dm, campaign, door, aloud, EVERYBODY);

        var story = player.get(address(campaign) + "/story")
                .andExpect(jsonPath("$.stage.scene").value(door.toString()))
                .andExpect(jsonPath("$.covers", hasSize(1)))
                .andExpect(jsonPath("$.covers[0].title").value("La puerta del faro"))
                .andExpect(jsonPath("$.covers[0].weather").value("RAIN"))
                .andExpect(jsonPath("$.covers[0].status").doesNotExist())
                .andExpect(jsonPath("$.covers[0].parent").doesNotExist())
                .andExpect(jsonPath("$.covers[0].backstage").doesNotExist())
                .andReturn();
        var seen = player.get(page(campaign, door))
                .andExpect(jsonPath("$.page.pieces", hasSize(1)))
                .andExpect(jsonPath("$.page.pieces[0].text").value("La puerta está **abierta**. La cuida Elvira"))
                .andReturn();
        for (var answer : List.of(story, seen)) {
            assertThat(answer.getResponse().getContentAsString())
                    .doesNotContain("murió", "traición", "Percepción", "muerta", "farera", "descalza")
                    .doesNotContain(elvira.toString(), secret.toString(), link.toString(), chapter.toString());
        }

        show(dm, campaign, door, link, EVERYBODY);
        player.get(page(campaign, elvira))
                .andExpect(jsonPath("$.page.cover.title").value("Una mujer empapada"))
                .andExpect(jsonPath("$.mentionedIn").value(contains(door.toString())));
        player.get(page(campaign, door))
                .andExpect(jsonPath("$.page.pieces", hasSize(2)))
                .andExpect(jsonPath("$.page.pieces[0].text")
                        .value("La puerta está **abierta**. La cuida [Elvira](page:" + elvira + ")"));

        // It stays in the diary when the scene is over, until the DM takes it back.
        present(dm, campaign, null).andExpect(status().isNoContent());
        player.get(page(campaign, door)).andExpect(status().isOk());
        show(dm, campaign, door, NOBODY);
        player.get(page(campaign, door)).andExpect(status().isNotFound());
        dm.get(page(campaign, door))
                .andExpect(jsonPath("$.page.pieces", hasSize(4)))
                .andExpect(jsonPath("$.page.cover.backstage.playersTitle").value("La puerta del faro"))
                .andExpect(jsonPath("$.page.cover.parent").value(chapter.toString()));
    }

    @Test
    void everythingIsClosedToWhoeverShouldNotDoIt() throws Exception {
        var door = addPage(dm, campaign, "SCENE", "La puerta");
        var text = addPiece(dm, campaign, door, "TEXT", "", "Huele a sal");
        show(dm, campaign, door, text, EVERYBODY);
        var stranger = people.signedIn("Iker");
        var inside = page(campaign, door) + "/pieces/" + text;
        var writing = Map.of("title", "", "cue", "", "text", "Yo", "version", 0);
        var onlyForTheDm = List.<Request>of(
                new Request(
                        HttpMethod.POST,
                        address(campaign) + "/pages",
                        Map.of("id", UUID.randomUUID(), "kind", "SCENE", "title", "Mía")),
                new Request(HttpMethod.PUT, page(campaign, door), scene("Mía", "", 0)),
                new Request(HttpMethod.DELETE, page(campaign, door), null),
                new Request(HttpMethod.PUT, page(campaign, door) + "/place", Map.of()),
                new Request(HttpMethod.PUT, page(campaign, door) + "/readers", EVERYBODY),
                new Request(HttpMethod.PUT, page(campaign, door) + "/face", Map.of("image", UUID.randomUUID())),
                new Request(HttpMethod.DELETE, page(campaign, door) + "/picture", null),
                new Request(HttpMethod.PUT, inside, writing),
                new Request(HttpMethod.PUT, inside + "/done", Map.of("done", true)),
                new Request(HttpMethod.PUT, inside + "/place", Map.of()),
                new Request(HttpMethod.PUT, inside + "/readers", EVERYBODY),
                new Request(HttpMethod.DELETE, inside, null),
                new Request(HttpMethod.PUT, address(campaign) + "/stage/scene", Map.of("scene", door)),
                new Request(HttpMethod.PUT, address(campaign) + "/stage/session", Map.of()),
                new Request(HttpMethod.GET, address(campaign) + "/secrets", null));

        for (var request : onlyForTheDm) {
            player.send(request.method(), request.path(), request.body()).andExpect(status().isForbidden());
            stranger.send(request.method(), request.path(), request.body()).andExpect(status().isNotFound());
        }
        uploadPicture(player, campaign, door).andExpect(status().isForbidden());
        for (var path : List.of("/story", "/pages/" + door, "/notes", "/search?words=sal")) {
            player.get(address(campaign) + path).andExpect(status().isOk());
            stranger.get(address(campaign) + path).andExpect(status().isNotFound());
            people.browser().get(address(campaign) + path).andExpect(status().isUnauthorized());
        }
        dm.get(page(campaign, door)).andExpect(jsonPath("$.page.pieces[0].text").value("Huele a sal"));
    }

    private record Request(HttpMethod method, String path, Object body) {}

    @Test
    void nothingOfAnotherCampaignCanBeReachedFromThisOne() throws Exception {
        var other = campaigns.withAPlayer();
        var theirs = addPage(other.dm(), other.id(), "SCENE", "Ajena");
        var secret = addPiece(other.dm(), other.id(), theirs, "SECRET", "Ajeno", "No es tuyo");
        var mine = addPage(dm, campaign, "SCENE", "La puerta");

        dm.get(page(campaign, theirs)).andExpect(status().isNotFound());
        dm.get(page(other.id(), theirs)).andExpect(status().isNotFound());
        dm.put(page(campaign, mine) + "/pieces/" + secret + "/readers", EVERYBODY)
                .andExpect(status().isNotFound());
        dm.delete(page(campaign, mine) + "/pieces/" + secret).andExpect(status().isNotFound());
        dm.put(
                        page(campaign, mine) + "/readers",
                        Map.of(
                                "everybody",
                                false,
                                "players",
                                List.of(other.player().id.value())))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.reason").value("READER_NOT_FOUND"));
        present(dm, campaign, theirs).andExpect(status().isNotFound());
        play(dm, campaign, theirs).andExpect(status().isNotFound());
        dm.get(address(campaign) + "/search?words=Ajeno")
                .andExpect(jsonPath("$").value(empty()));
    }

    @Test
    void theIndexTellsTheStoryInItsOrder() throws Exception {
        var loose = addPage(dm, campaign, "SCENE", "Suelta");
        var free = addPage(dm, campaign, "CHAPTER", "Capítulo sin acto");
        var act = addPage(dm, campaign, "ACT", "Acto");
        var second = addPage(dm, campaign, "CHAPTER", "Capítulo segundo", act);
        var first = addPage(dm, campaign, "CHAPTER", "Capítulo primero", act);
        dm.put(page(campaign, first) + "/place", Map.of("parent", act)).andExpect(status().isNoContent());
        var scenes = List.of(
                addPage(dm, campaign, "SCENE", "Uno", first),
                addPage(dm, campaign, "SCENE", "Dos", second),
                addPage(dm, campaign, "SCENE", "Tres", free),
                loose);
        for (var scene : scenes) {
            show(dm, campaign, scene, EVERYBODY);
        }

        for (var who : List.of(dm, player)) {
            who.get(address(campaign) + "/story")
                    .andExpect(jsonPath("$.covers[?(@.kind == 'SCENE')].title")
                            .value(contains("Uno", "Dos", "Tres", "Suelta")));
        }
        player.get(page(campaign, scenes.get(1)))
                .andExpect(jsonPath("$.page.after").value(scenes.get(0).toString()));
        dm.get(page(campaign, scenes.get(1))).andExpect(jsonPath("$.page.after").doesNotExist());
    }

    // Pictures

    @Test
    void aPictureIsForWhoeverSeesWhereItIs() throws Exception {
        var door = addPage(dm, campaign, "SCENE", "La puerta");
        uploadPicture(dm, campaign, door).andExpect(status().isNoContent());
        var piece = addPicture(dm, campaign, door);
        var onTop = "/api/v1/images/" + read(dm, page(campaign, door), "$.page.cover.picture");
        var inside = "/api/v1/images/" + read(dm, page(campaign, door), "$.page.pieces[0].picture");

        player.get(onTop).andExpect(status().isNotFound());
        show(dm, campaign, door, EVERYBODY);
        player.get(onTop).andExpect(status().isOk());
        player.get(onTop + "/small").andExpect(status().isOk());
        player.get(inside).andExpect(status().isNotFound());

        show(
                dm,
                campaign,
                door,
                piece,
                Map.of("everybody", false, "players", List.of(table.player().id.value())));
        player.get(inside).andExpect(status().isOk());
        var lucia = campaigns.join(campaign, "Lucía");
        lucia.get(onTop).andExpect(status().isOk());
        lucia.get(inside).andExpect(status().isNotFound());

        show(dm, campaign, door, NOBODY);
        player.get(onTop).andExpect(status().isNotFound());
        player.get(inside).andExpect(status().isNotFound());
    }

    @Test
    void theFilesGoAwayWithWhatTheyWereIn() throws Exception {
        var folder = images.resolve(campaign);
        var door = addPage(dm, campaign, "SCENE", "La puerta");
        uploadPicture(dm, campaign, door).andExpect(status().isNoContent());
        uploadPicture(dm, campaign, door).andExpect(status().isNoContent());
        assertThat(folder).isDirectoryContaining(file -> true);
        assertThat(filesIn(folder)).isEqualTo(2);

        var piece = addPicture(dm, campaign, door);
        assertThat(filesIn(folder)).isEqualTo(4);
        dm.delete(page(campaign, door) + "/pieces/" + piece).andExpect(status().isNoContent());
        assertThat(filesIn(folder)).as("they stay while it can come back").isEqualTo(4);
        dm.delete("/api/v1/trash/" + piece).andExpect(status().isNoContent());
        assertThat(filesIn(folder)).isEqualTo(2);

        addPicture(dm, campaign, door);
        dm.delete(page(campaign, door)).andExpect(status().isNoContent());
        dm.delete("/api/v1/trash/" + door).andExpect(status().isNoContent());
        assertThat(filesIn(folder)).isZero();

        addPicture(dm, campaign, addPage(dm, campaign, "PLACE", "El faro"));
        dm.delete(address(campaign)).andExpect(status().isNoContent());
        dm.delete("/api/v1/trash/" + campaign).andExpect(status().isNoContent());
        assertThat(folder).doesNotExist();
    }

    private static long filesIn(Path folder) throws Exception {
        try (var files = Files.list(folder)) {
            return files.count();
        }
    }

    @Test
    void theFaceOfAPersonIsTheOneOfTheirToken() throws Exception {
        var elvira = addPage(dm, campaign, "PERSON", "Elvira");
        var face = JsonPath.<String>read(
                dm.upload(
                                address(campaign) + "/token-images",
                                Map.of("image", Pictures.webp()),
                                Map.of("name", "Elvira"))
                        .andReturn()
                        .getResponse()
                        .getContentAsString(),
                "$.id");

        dm.put(page(campaign, elvira) + "/face", Map.of("image", UUID.randomUUID()))
                .andExpect(status().isNotFound());
        dm.put(page(campaign, elvira) + "/face", Map.of("image", face)).andExpect(status().isNoContent());
        player.get("/api/v1/images/" + face).andExpect(status().isNotFound());
        show(dm, campaign, elvira, EVERYBODY);
        player.get("/api/v1/images/" + face).andExpect(status().isOk());

        dm.delete(page(campaign, elvira)).andExpect(status().isNoContent());
        dm.get("/api/v1/images/" + face).andExpect(status().isOk());
    }

    // What is wrong

    @Test
    void whatMakesNoSenseIsRefused() throws Exception {
        var door = addPage(dm, campaign, "SCENE", "La puerta");
        var note = addPiece(dm, campaign, door, "NOTE", "", "CD 13");
        var pieces = page(campaign, door) + "/pieces";
        var link = Map.of("id", UUID.randomUUID(), "kind", "LINK", "title", "", "cue", "", "text", "");
        var tooLong = Map.of("title", "", "cue", "", "text", "a".repeat(8001), "version", 0);

        dm.put(page(campaign, door), cover("Sin estado", "", 0))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.reason").value("PAGE_NOT_VALID"));
        dm.put(page(campaign, door), scene("Otra versión", "", 7)).andExpect(status().isConflict());
        dm.put(pieces + "/" + note + "/readers", EVERYBODY)
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.reason").value("NEVER_SHOWN"));
        dm.post(pieces, link)
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.reason").value("PIECE_NOT_VALID"));
        dm.put(pieces + "/" + note, tooLong)
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.reason").value("TEXT_TOO_LONG"));
        dm.post(address(campaign) + "/pages", Map.of("id", UUID.randomUUID(), "kind", "DRAGON", "title", "x"))
                .andExpect(status().isBadRequest());
        dm.post(address(campaign) + "/pages", Map.of("id", UUID.randomUUID(), "kind", "SCENE", "title", " "))
                .andExpect(status().isBadRequest());
        var withMap = scene("Con un mapa ajeno", "", 0);
        withMap.put("map", UUID.randomUUID());
        dm.put(page(campaign, door), withMap)
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.reason").value("MAP_NOT_FOUND"));
    }

    // People who come and go

    @Test
    void whatWasOnlyForSomebodyWhoLeavesIsForNobody() throws Exception {
        var door = addPage(dm, campaign, "SCENE", "La puerta");
        var secret = addPiece(dm, campaign, door, "SECRET", "La llave", "La tienes tú");
        show(
                dm,
                campaign,
                door,
                secret,
                Map.of("everybody", false, "players", List.of(table.player().id.value())));
        var note = UUID.randomUUID();
        player.post(address(campaign) + "/notes", note(note, door, "Tengo la llave", false))
                .andExpect(status().isNoContent());

        player.delete(address(campaign) + "/membership").andExpect(status().isNoContent());

        dm.get(page(campaign, door))
                .andExpect(
                        jsonPath("$.page.pieces[0].backstage.readers.players").value(empty()))
                .andExpect(jsonPath("$.page.cover.backstage.readers.players").value(empty()));
        dm.get(address(campaign) + "/notes").andExpect(jsonPath("$[0].text").value("Tengo la llave"));

        player.post("/api/v1/account/deletion", Map.of("password", People.PASSWORD))
                .andExpect(status().isNoContent());
        dm.get(address(campaign) + "/notes").andExpect(jsonPath("$").value(empty()));
    }

    @Test
    void theNotesOfAPlayerAreForThemAndForTheDm() throws Exception {
        var lucia = campaigns.join(campaign, "Lucía");
        var mine = UUID.randomUUID();
        var notes = address(campaign) + "/notes";
        player.post(notes, note(mine, null, "La capitana miente", false)).andExpect(status().isNoContent());

        dm.get(notes).andExpect(jsonPath("$[0].author").value(table.player().id.toString()));
        lucia.get(notes).andExpect(jsonPath("$").value(empty()));
        var change = Map.of("title", "Pistas", "text", "La capitana miente", "shared", true, "version", 0);
        dm.put(notes + "/" + mine, change).andExpect(status().isForbidden());
        lucia.put(notes + "/" + mine, change).andExpect(status().isNotFound());
        player.put(notes + "/" + mine, change).andExpect(status().isNoContent());

        lucia.put(notes + "/" + mine, Map.of("title", "Pistas", "text", "Y Tomás", "shared", true, "version", 1))
                .andExpect(status().isNoContent());
        player.put(notes + "/" + mine, Map.of("title", "", "text", "Tarde", "shared", true, "version", 1))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.reason").value("NOTE_CHANGED"));
        player.get(notes)
                .andExpect(jsonPath("$[0].text").value("Y Tomás"))
                .andExpect(jsonPath("$[0].changedBy").value(lucia.id.toString()));
        player.delete(notes + "/" + mine).andExpect(status().isNoContent());
        lucia.get(notes).andExpect(jsonPath("$").value(empty()));
    }

    // Searching

    private List<String> find(Browser who, String words) throws Exception {
        var answer = who.get(address(campaign) + "/search?words=" + words)
                .andExpect(status().isOk())
                .andReturn();
        return JsonPath.read(answer.getResponse().getContentAsString(), "$[*].page");
    }

    @Test
    void itFindsWordsInSpanish() throws Exception {
        var door = addPage(dm, campaign, "SCENE", "La puerta del faro");
        var song = addPage(dm, campaign, "LORE", "Una canción de cuna");
        addPiece(dm, campaign, door, "NOTE", "", "Los **barcos** ya no vuelven");

        for (var words : List.of("barco", "BARCOS", "barc", "ya vuelven barcos")) {
            assertThat(find(dm, words)).as(words).containsExactly(door.toString());
        }
        for (var words : List.of("cancion", "canción", "canciones", "canc")) {
            assertThat(find(dm, words)).as(words).containsExactly(song.toString());
        }
        assertThat(find(dm, "barco canción")).isEmpty();
        assertThat(find(dm, "%27%29%3B drop table page")).isEmpty();
        dm.get(address(campaign) + "/search?words=barco")
                .andExpect(jsonPath("$[0].words[*].text").value(contains("Los ", "barcos", " ya no vuelven")))
                .andExpect(jsonPath("$[0].words[*].wanted").value(contains(false, true, false)));
    }

    @Test
    void aTitleGoesBeforeAText() throws Exception {
        var door = addPage(dm, campaign, "SCENE", "La puerta");
        addPiece(dm, campaign, door, "TEXT", "", "Se ve el faro, y otra vez el faro, y el faro");
        var lighthouse = addPage(dm, campaign, "PLACE", "El faro");

        assertThat(find(dm, "faro")).containsExactly(lighthouse.toString(), door.toString());
    }

    @Test
    void aPlayerOnlyFindsWhatTheyCanRead() throws Exception {
        var elvira = addPage(dm, campaign, "PERSON", "Elvira");
        dm.put(page(campaign, elvira), cover("Elvira", "Una mujer empapada", 0)).andExpect(status().isNoContent());
        var shown = addPiece(dm, campaign, elvira, "TEXT", "", "Cuida el faro desde siempre");
        addPiece(dm, campaign, elvira, "SECRET", "Es un fantasma", "Se ahogó la tercera noche");
        assertThat(find(player, "mujer")).isEmpty();

        show(dm, campaign, elvira, shown, EVERYBODY);

        assertThat(find(player, "mujer")).containsExactly(elvira.toString());
        assertThat(find(player, "faro")).containsExactly(elvira.toString());
        for (var hidden : List.of("Elvira", "fantasma", "ahogó")) {
            assertThat(find(player, hidden)).as(hidden).isEmpty();
            assertThat(find(dm, hidden)).as(hidden).containsExactly(elvira.toString());
        }
        var note = UUID.randomUUID();
        player.post(address(campaign) + "/notes", note(note, null, "Sospecho de la capitana", false));
        player.get(address(campaign) + "/search?words=capitana")
                .andExpect(jsonPath("$[0].note").value(note.toString()));
        campaigns
                .join(campaign, "Lucía")
                .get(address(campaign) + "/search?words=capitana")
                .andExpect(jsonPath("$").value(empty()));
    }

    /** The database has the last word, in case the code is ever wrong. */
    @Test
    void theDatabaseDoesNotLetANoteBeShownEither() throws Exception {
        var door = addPage(dm, campaign, "SCENE", "La puerta");
        addPiece(dm, campaign, door, "NOTE", "", "CD 13");

        assertThatThrownBy(() -> database.sql("update piece set shown_to_all = true where page_id = ?")
                        .param(door)
                        .update())
                .hasMessageContaining("piece_check");
    }
}
