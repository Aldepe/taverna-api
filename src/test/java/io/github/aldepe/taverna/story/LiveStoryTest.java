package io.github.aldepe.taverna.story;

import static io.github.aldepe.taverna.story.Stories.EVERYBODY;
import static io.github.aldepe.taverna.story.Stories.addLink;
import static io.github.aldepe.taverna.story.Stories.addPage;
import static io.github.aldepe.taverna.story.Stories.addPiece;
import static io.github.aldepe.taverna.story.Stories.address;
import static io.github.aldepe.taverna.story.Stories.cover;
import static io.github.aldepe.taverna.story.Stories.note;
import static io.github.aldepe.taverna.story.Stories.page;
import static io.github.aldepe.taverna.story.Stories.play;
import static io.github.aldepe.taverna.story.Stories.present;
import static io.github.aldepe.taverna.story.Stories.show;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import io.github.aldepe.taverna.Campaigns;
import io.github.aldepe.taverna.Campaigns.Table;
import io.github.aldepe.taverna.IntegrationTest;
import io.github.aldepe.taverna.People.Person;
import io.github.aldepe.taverna.images.Pictures;
import io.github.aldepe.taverna.live.Device;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.web.server.LocalServerPort;

@IntegrationTest
class LiveStoryTest {

    @Autowired
    Campaigns campaigns;

    @LocalServerPort
    int port;

    private Table table;
    private String campaign;
    private Person dm;
    private Person lucia;
    private Device jonHears;
    private Device luciaHears;

    @BeforeEach
    void twoPlayersInFrontOfTheScreen() throws Exception {
        table = campaigns.withAPlayer();
        campaign = table.id();
        dm = table.dm();
        lucia = campaigns.join(campaign, "Lucía");
        jonHears = Device.of(table.player(), port).enter(campaign);
        luciaHears = Device.of(lucia, port).enter(campaign);
    }

    @AfterEach
    void theyGo() {
        jonHears.close();
        luciaHears.close();
    }

    @Test
    void aSceneGetsToEverybodyAndItsSecretsToNobody() throws Exception {
        var door = addPage(dm, campaign, "SCENE", "La puerta del faro");
        var elvira = addPage(dm, campaign, "PERSON", "Elvira, la farera");
        dm.put(page(campaign, elvira), cover("Elvira, la farera", "Una mujer empapada", 0))
                .andExpect(status().isNoContent());
        var aloud = addPiece(dm, campaign, door, "TEXT", "", "La puerta está abierta");
        addPiece(dm, campaign, door, "NOTE", "", "Percepción CD 13");
        addPiece(dm, campaign, door, "SECRET", "Está muerta", "Desde la tercera noche");
        var link = addLink(dm, campaign, door, elvira);

        present(dm, campaign, door).andExpect(status().isNoContent());
        for (var player : List.of(jonHears, luciaHears)) {
            var page = player.hears("PAGE").get("page");
            assertThat(page.at("/cover/title").asString()).isEqualTo("La puerta del faro");
            assertThat(page.get("pieces")).isEmpty();
            assertThat(player.hears("STAGE").at("/stage/scene").asString()).isEqualTo(door.toString());
        }

        show(dm, campaign, door, aloud, EVERYBODY);
        var shown = jonHears.hears("PAGE");
        assertThat(shown.at("/page/pieces/0/text").asString()).isEqualTo("La puerta está abierta");
        assertThat(shown.get("isNew").asBoolean()).isFalse();
        assertThat(shown.get("newPieces").toString()).isEqualTo("[\"" + aloud + "\"]");

        show(dm, campaign, door, link, EVERYBODY);
        assertThat(jonHears.hears("PAGE").at("/page/cover/title").asString()).isEqualTo("Una mujer empapada");
        assertThat(jonHears.hears("PAGE").at("/page/pieces/1/link").asString()).isEqualTo(elvira.toString());

        present(dm, campaign, null).andExpect(status().isNoContent());
        assertThat(jonHears.hears("STAGE").get("stage")).isEmpty();
        assertThat(jonHears.everything() + luciaHears.everything())
                .doesNotContain("farera", "Percepción", "muerta", "tercera", "backstage");
    }

    @Test
    void whatIsForOneDoesNotMakeANoiseForTheOthers() throws Exception {
        var door = addPage(dm, campaign, "SCENE", "La puerta del faro");
        show(dm, campaign, door, EVERYBODY);
        jonHears.hears("PAGE");
        luciaHears.hears("PAGE");
        var secret = addPiece(dm, campaign, door, "SECRET", "La llave", "La llevas en el bolsillo");

        show(dm, campaign, door, secret, Map.of("everybody", false, "players", List.of(lucia.id.value())));
        assertThat(luciaHears.hears("PAGE").at("/page/pieces/0/aside").asBoolean())
                .isTrue();

        // The next thing that Jon hears is the next thing that is for him.
        var aloud = addPiece(dm, campaign, door, "TEXT", "", "Alguien baja");
        show(dm, campaign, door, aloud, EVERYBODY);
        var page = jonHears.hears("PAGE").get("page");
        assertThat(page.get("pieces")).hasSize(1);
        assertThat(jonHears.everything()).doesNotContain("llave", "bolsillo");
    }

    @Test
    void aMapTakesTheSceneAway() throws Exception {
        var door = addPage(dm, campaign, "SCENE", "La puerta del faro");
        present(dm, campaign, door).andExpect(status().isNoContent());
        jonHears.hears("PAGE");
        jonHears.hears("STAGE");
        var grid = Map.of("kind", "SQUARE", "size", 10, "x", 0, "y", 0, "visible", true, "metres", 1.5);
        var map = JsonPath.<String>read(
                dm.upload(
                                address(campaign) + "/maps",
                                Map.of("image", Pictures.webp(), "small", Pictures.webp()),
                                Map.of("map", Map.of("name", "La costa", "grid", grid)))
                        .andReturn()
                        .getResponse()
                        .getContentAsString(),
                "$.id");

        for (var times = 0; times < 2; times++) {
            dm.put(address(campaign) + "/table/map", Map.of("map", map)).andExpect(status().isNoContent());
            if (times == 0) {
                assertThat(jonHears.hears("TABLE").get("map").asString()).isEqualTo(map);
            }
            assertThat(jonHears.hears("STAGE").get("stage")).isEmpty();
            // Also when the map was already on the table.
            present(dm, campaign, door).andExpect(status().isNoContent());
            assertThat(jonHears.hears("STAGE").at("/stage/scene").asString()).isEqualTo(door.toString());
        }
    }

    @Test
    void aSessionKnowsWhoCame() throws Exception {
        var session = addPage(dm, campaign, "SESSION", "Sesión 4");
        luciaHears.close();
        jonHears.seesHere("Jon");

        play(dm, campaign, session).andExpect(status().isNoContent());
        assertThat(jonHears.hears("PAGE").at("/page/guests").toString()).isEqualTo("[\"" + table.player().id + "\"]");
        assertThat(jonHears.hears("STAGE").at("/stage/session").asString()).isEqualTo(session.toString());

        luciaHears = Device.of(lucia, port).enter(campaign);
        assertThat(jonHears.hears("PAGE").at("/page/guests")).hasSize(2);
        dm.get(page(campaign, session))
                .andExpect(jsonPath("$.page.guests")
                        .value(containsInAnyOrder(table.player().id.toString(), lucia.id.toString())));
        play(dm, campaign, null).andExpect(status().isNoContent());
        assertThat(jonHears.hears("PAGE").at("/page/cover/status").asString()).isEqualTo("DONE");
        assertThat(jonHears.hears("STAGE").get("stage")).isEmpty();
    }

    @Test
    void aSharedNoteIsThereForEverybodyAtOnce() throws Exception {
        var note = UUID.randomUUID();
        var notes = address(campaign) + "/notes";
        table.player().post(notes, note(note, null, "Solo mía", false)).andExpect(status().isNoContent());
        jonHears.hears("NOTE");

        table.player()
                .put(notes + "/" + note, Map.of("title", "", "text", "De todos", "shared", true, "version", 0))
                .andExpect(status().isNoContent());
        assertThat(luciaHears.hears("NOTE").at("/note/text").asString()).isEqualTo("De todos");

        table.player().delete(notes + "/" + note).andExpect(status().isNoContent());
        assertThat(luciaHears.hears("NOTE_GONE").get("note").asString()).isEqualTo(note.toString());
        assertThat(luciaHears.everything()).doesNotContain("Solo mía");
    }
}
