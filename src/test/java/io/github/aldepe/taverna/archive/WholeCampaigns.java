package io.github.aldepe.taverna.archive;

import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import io.github.aldepe.taverna.Campaigns;
import io.github.aldepe.taverna.People.Person;
import io.github.aldepe.taverna.heroes.domain.Draft;
import io.github.aldepe.taverna.heroes.infrastructure.view.BuildView;
import io.github.aldepe.taverna.images.Pictures;
import io.github.aldepe.taverna.story.Stories;
import io.github.aldepe.taverna.tabletop.Maps;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.boot.test.context.TestComponent;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.web.servlet.ResultActions;

/**
 * Campaigns with something of everything that there can be in one, to see that nothing gets lost. ArchiveTablesTest fails
 * when there is a table without anything in it, so whoever adds one finds out here.
 */
@TestComponent
public class WholeCampaigns {

    private static final ClassPathResource REST = new ClassPathResource("archive/rest-of-a-campaign.sql");

    private final Campaigns campaigns;
    private final JdbcClient database;

    WholeCampaigns(Campaigns campaigns, JdbcClient database) {
        this.campaigns = campaigns;
        this.database = database;
    }

    /** @param things the identifiers, by their names in the file with the rest */
    public record Whole(String id, Person dm, Person player, Map<String, UUID> things) {

        public String address() {
            return "/api/v1/campaigns/" + id;
        }

        public UUID the(String thing) {
            return things.get(thing);
        }
    }

    public Whole create() throws Exception {
        var table = campaigns.withAPlayer();
        var dm = table.dm();
        var player = table.player();
        var whole = new Whole(table.id(), dm, player, new HashMap<>());
        var things = whole.things();
        things.put("campaign", UUID.fromString(table.id()));
        things.put("dm", dm.id.value());
        things.put("player", player.id.value());

        things.put("scene", Stories.addPage(dm, table.id(), "SCENE", "La puerta del faro"));
        things.put("place", Stories.addPage(dm, table.id(), "PLACE", "El faro"));
        things.put("cave", Stories.addPage(dm, table.id(), "PLACE", "La cueva de la marea", whole.the("place")));
        things.put("session", Stories.addPage(dm, table.id(), "SESSION", "La primera noche"));
        things.put("ambush", Stories.addPage(dm, table.id(), "ENCOUNTER", "Emboscada en el muelle"));
        Stories.show(dm, table.id(), whole.the("place"), Stories.EVERYBODY);
        things.put("secret", piece(whole, "SECRET", "Abajo vive [El faro](page:" + whole.the("place") + ")"));
        piece(whole, "NOTE", "Es una trampa");
        dm.upload(
                        Stories.page(table.id(), whole.the("scene")) + "/picture",
                        Map.of("image", Pictures.webp(), "small", Pictures.webp()),
                        Map.of())
                .andExpect(status().is2xxSuccessful());
        things.put("note", UUID.randomUUID());
        player.post(
                        whole.address() + "/notes",
                        Map.of(
                                "id",
                                whole.the("note"),
                                "title",
                                "",
                                "text",
                                "El farero miente",
                                "shared",
                                false,
                                "page",
                                whole.the("place")))
                .andExpect(status().isNoContent());

        things.put("map", UUID.fromString(Maps.add(dm, table.id(), "La costa")));
        things.put(
                "token-image",
                idOf(dm.upload(
                        whole.address() + "/token-images",
                        Map.of("image", Pictures.webp()),
                        Map.of("name", "Esqueleto"))));
        things.put(
                "world",
                idOf(dm.upload(
                        whole.address() + "/atlas",
                        Map.of("image", Pictures.webp(), "small", Pictures.webp()),
                        Map.of("map", Map.of("name", "Costa de Sal")))));
        pin(whole, "place", 5, "LIGHTHOUSE");
        pin(whole, "cave", 20, "CAVE");

        dm.put(whole.address() + "/heroes/level", Map.of("level", 5)).andExpect(status().isNoContent());
        things.put("hero", UUID.randomUUID());
        var sheet = new HashMap<String, Object>(Map.of("name", "Sir Aldric", "version", 0));
        sheet.put("emblem", Map.of("drawing", "winged-sword", "enamel", "GOLD"));
        sheet.put("build", BuildView.of(Draft.aldric().build()));
        player.put(whole.address() + "/heroes/" + whole.the("hero"), sheet).andExpect(status().isNoContent());

        things.put("beast", entry(whole, "Wolf"));
        things.put("monster", ownMonster(whole));
        for (var name : List.of("goblin", "wolf", "enemy", "tie")) {
            things.put(name, UUID.randomUUID());
        }
        database.sql(rest()).params(things).update();
        return whole;
    }

    private static String rest() throws IOException {
        return REST.getContentAsString(StandardCharsets.UTF_8);
    }

    private static UUID piece(Whole whole, String kind, String text) throws Exception {
        var id = UUID.randomUUID();
        whole.dm()
                .post(
                        Stories.page(whole.id(), whole.the("scene")) + "/pieces",
                        Map.of("id", id, "kind", kind, "title", "", "cue", "", "text", text))
                .andExpect(status().isNoContent());
        return id;
    }

    private static void pin(Whole whole, String place, int at, String mark) throws Exception {
        whole.dm()
                .put(
                        whole.address() + "/atlas/" + whole.the("world") + "/pins/" + whole.the(place),
                        Map.of("x", at, "y", at, "mark", mark, "size", 2, "turn", 0))
                .andExpect(status().isNoContent());
    }

    private static UUID entry(Whole whole, String english) throws Exception {
        var found = whole.dm().get(whole.address() + "/catalogue?kinds=MONSTER&text=" + english);
        return UUID.fromString(JsonPath.read(textOf(found), "$[0].id"));
    }

    /** One that the DM has written, with its own face, and that they have in all of their campaigns. */
    private static UUID ownMonster(Whole whole) throws Exception {
        var id = UUID.randomUUID();
        String original = textOf(whole.dm().get(whole.address() + "/catalogue/" + entry(whole, "Goblin Warrior")));
        whole.dm()
                .post(
                        whole.address() + "/monsters",
                        Map.of("id", id, "name", "Trasgo tuerto", "monster", JsonPath.read(original, "$.monster")))
                .andExpect(status().isNoContent());
        whole.dm()
                .upload(whole.address() + "/monsters/" + id + "/face", Map.of("image", Pictures.webp()), Map.of())
                .andExpect(status().is2xxSuccessful());
        return id;
    }

    private static UUID idOf(ResultActions answer) throws Exception {
        return UUID.fromString(JsonPath.read(textOf(answer.andExpect(status().is2xxSuccessful())), "$.id"));
    }

    private static String textOf(ResultActions answer) throws Exception {
        return answer.andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
    }
}
