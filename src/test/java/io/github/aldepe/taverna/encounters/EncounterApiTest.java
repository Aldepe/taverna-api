package io.github.aldepe.taverna.encounters;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import io.github.aldepe.taverna.Campaigns;
import io.github.aldepe.taverna.Campaigns.Table;
import io.github.aldepe.taverna.IntegrationTest;
import io.github.aldepe.taverna.People.Person;
import io.github.aldepe.taverna.images.Pictures;
import io.github.aldepe.taverna.live.Device;
import io.github.aldepe.taverna.story.Stories;
import io.github.aldepe.taverna.tabletop.Maps;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.web.servlet.ResultActions;
import tools.jackson.databind.JsonNode;

@IntegrationTest
class EncounterApiTest {

    @Autowired
    Campaigns campaigns;

    @LocalServerPort
    int port;

    private Table table;
    private Person dm;
    private String campaign;
    private String map;
    private UUID ambush;
    private String goblin;

    @BeforeEach
    void anEncounterOnAMap() throws Exception {
        table = campaigns.withAPlayer();
        dm = table.dm();
        campaign = "/api/v1/campaigns/" + table.id();
        map = Maps.add(dm, table.id(), "El muelle");
        ambush = Stories.addPage(dm, table.id(), "ENCOUNTER", "Emboscada en el muelle");
        chooseMap(map);
        goblin = monster("Goblin Warrior");
    }

    private void chooseMap(String which) throws Exception {
        String page = dm.get(Stories.page(table.id(), ambush))
                .andReturn()
                .getResponse()
                .getContentAsString();
        var cover = new HashMap<String, Object>(Map.of(
                "title",
                "Emboscada en el muelle",
                "playersTitle",
                "",
                "tags",
                List.of(),
                "status",
                "READY",
                "map",
                which,
                "focus",
                Map.of("x", 50, "y", 50),
                "version",
                JsonPath.<Integer>read(page, "$.page.cover.backstage.version")));
        dm.put(Stories.page(table.id(), ambush), cover).andExpect(status().isNoContent());
    }

    private String monster(String english) throws Exception {
        String found = dm.get(campaign + "/catalogue?kinds=MONSTER&text=" + english)
                .andReturn()
                .getResponse()
                .getContentAsString();
        return JsonPath.read(found, "$[0].id");
    }

    private String encounter() {
        return campaign + "/encounters/" + ambush;
    }

    private UUID addEnemy(String kind, Object who) throws Exception {
        var id = UUID.randomUUID();
        dm.post(encounter() + "/enemies", Map.of("id", id, "kind", kind, "who", who))
                .andExpect(status().isNoContent());
        return id;
    }

    private static Map<String, Object> arrival(Object who, double x) {
        return Map.of("token", UUID.randomUUID(), "who", who, "x", x, "y", 5);
    }

    private ResultActions bring(Person who, Object kind, boolean hidden, List<Map<String, Object>> arrivals)
            throws Exception {
        var body = new HashMap<String, Object>(Map.of("kind", kind, "hidden", hidden, "arrivals", arrivals));
        if (kind.equals("ENEMY")) {
            body.put("encounter", ambush);
        }
        return who.post(campaign + "/maps/" + map + "/arrivals", body);
    }

    @Test
    void theDmPreparesItAtHome() throws Exception {
        dm.get(encounter())
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.characters").value(1))
                .andExpect(jsonPath("$.level").value(1))
                .andExpect(jsonPath("$.enemies", hasSize(0)));

        dm.put(encounter() + "/party", Map.of("characters", 4, "level", 3)).andExpect(status().isNoContent());
        var goblins = addEnemy("MONSTER", goblin);
        addEnemy("MONSTER", monster("Adult Red Dragon"));
        dm.put(encounter() + "/enemies/" + goblins, Map.of("name", "Goblin del muelle", "count", 3, "hitPoints", 12))
                .andExpect(status().isNoContent());
        var spots = List.of(Map.of("x", 3, "y", 4), Map.of("x", 7.5, "y", 4));
        dm.put(encounter() + "/enemies/" + goblins + "/spots", Map.of("spots", spots))
                .andExpect(status().isNoContent());
        dm.put(encounter() + "/lair", Map.of("inLair", true)).andExpect(status().isNoContent());

        dm.get(encounter())
                .andExpect(jsonPath("$.characters").value(4))
                .andExpect(jsonPath("$.enemies[*].name", contains("Goblin del muelle", "Dragón rojo adulto")))
                .andExpect(jsonPath("$.enemies[0].count").value(3))
                .andExpect(jsonPath("$.enemies[0].hitPoints").value(12))
                .andExpect(jsonPath("$.enemies[0].monsterHitPoints").value(10))
                .andExpect(jsonPath("$.enemies[0].monsterName").value("Guerrero goblin"))
                .andExpect(jsonPath("$.enemies[0].experience").value(50))
                .andExpect(jsonPath("$.enemies[0].spots", hasSize(2)))
                .andExpect(jsonPath("$.enemies[1].size").value(3))
                // In its lair it is worth more.
                .andExpect(jsonPath("$.enemies[1].experience").value(20000));

        // The next one is for the same party.
        var another = Stories.addPage(dm, table.id(), "ENCOUNTER", "La guarida");
        dm.get(campaign + "/encounters/" + another)
                .andExpect(jsonPath("$.characters").value(4))
                .andExpect(jsonPath("$.level").value(3));

        dm.delete(encounter() + "/enemies/" + goblins).andExpect(status().isNoContent());
        dm.get(encounter()).andExpect(jsonPath("$.enemies[*].name", contains("Dragón rojo adulto")));
        // On another map, the spots of before do not mean anything.
        chooseMap(Maps.add(dm, table.id(), "La cueva"));
        dm.get(encounter()).andExpect(jsonPath("$.enemies[0].spots", hasSize(0)));
    }

    @Test
    void forAPlayerThereIsNothingToFindOut() throws Exception {
        addEnemy("MONSTER", goblin);

        table.player().get(encounter()).andExpect(status().isForbidden());
        table.player().get(Stories.page(table.id(), ambush)).andExpect(status().isNotFound());
        table.player().get(campaign + "/story").andExpect(jsonPath("$.covers", hasSize(0)));
        table.player().get(campaign + "/search?words=emboscada").andExpect(jsonPath("$", hasSize(0)));
        for (var address : List.of("/party", "/lair")) {
            table.player()
                    .put(encounter() + address, Map.of("characters", 1, "level", 1, "inLair", true))
                    .andExpect(status().isForbidden());
        }
        table.player()
                .post(encounter() + "/enemies", Map.of("id", UUID.randomUUID(), "kind", "MONSTER", "who", goblin))
                .andExpect(status().isForbidden());
        bring(table.player(), "MONSTER", false, List.of(arrival(goblin, 5))).andExpect(status().isForbidden());
        dm.put(Stories.page(table.id(), ambush) + "/readers", Stories.EVERYBODY)
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.reason").value("NEVER_SHOWN"));
    }

    @Test
    void nothingOfAnotherCampaignCanBeTouchedFromThisOne() throws Exception {
        var enemy = addEnemy("MONSTER", goblin);
        var other = campaigns.withAPlayer();
        var there = "/api/v1/campaigns/" + other.id();
        var otherMap = Maps.add(other.dm(), other.id(), "Otro mapa");

        other.dm().get(there + "/encounters/" + ambush).andExpect(status().isNotFound());
        other.dm().get(encounter()).andExpect(status().isNotFound());
        other.dm()
                .put(there + "/encounters/" + ambush + "/party", Map.of("characters", 1, "level", 1))
                .andExpect(status().isNotFound());
        var body = Map.of("kind", "ENEMY", "encounter", ambush, "hidden", true, "arrivals", List.of(arrival(enemy, 5)));
        other.dm().post(there + "/maps/" + otherMap + "/arrivals", body).andExpect(status().isNotFound());
        other.dm().post(there + "/maps/" + map + "/arrivals", body).andExpect(status().isNotFound());
        dm.post(campaign + "/maps/" + otherMap + "/arrivals", body).andExpect(status().isNotFound());
    }

    /** Everything that a device has heard until nothing else comes about these tokens. */
    private static List<JsonNode> tokensHeardBy(Device device, int howMany) throws Exception {
        var tokens = new ArrayList<JsonNode>();
        while (tokens.size() < howMany) {
            var message = device.hears();
            if (message.get("type").asString().equals("TOKEN")) {
                tokens.add(message.get("token"));
            }
        }
        return tokens;
    }

    @Test
    void fromTheBookToTheTableWithoutAPlayerFindingOut() throws Exception {
        var goblins = addEnemy("MONSTER", goblin);
        var dragon = addEnemy("MONSTER", monster("Adult Red Dragon"));
        Maps.show(dm, table.id(), map).andExpect(status().isNoContent());
        try (var screen = Device.of(dm, port).enter(table.id());
                var player = Device.of(table.player(), port).enter(table.id())) {
            var arrivals = List.of(arrival(goblins, 2), arrival(goblins, 4), arrival(dragon, 7));
            bring(dm, "ENEMY", true, arrivals).andExpect(status().isNoContent());
            // The answer got lost, and the web sends it again.
            bring(dm, "ENEMY", true, arrivals).andExpect(status().isNoContent());

            var seen = tokensHeardBy(screen, 3);
            assertThat(seen)
                    .extracting(token -> token.at("/creature/name").asString())
                    .containsExactly("Guerrero goblin 1", "Guerrero goblin 2", "Dragón rojo adulto");
            assertThat(seen.getLast().at("/creature/health/max").asInt()).isEqualTo(256);
            assertThat(seen.getLast().at("/creature/sheet/armorClass").asInt()).isEqualTo(19);
            assertThat(seen.getLast()
                            .at("/creature/sheet/secrets/nature/powers")
                            .valueStream()
                            .map(power -> power.get("kind").asString())
                            .toList())
                    .contains("FEATURE", "SPELL", "LEGENDARY_ACTIONS");
            dm.get(encounter()).andExpect(jsonPath("$.begunAt").exists());
            dm.get(campaign + "/maps/" + map).andExpect(jsonPath("$.tokens", hasSize(3)));

            // Out of the shadows, one of them.
            var token = arrivals.getLast().get("token");
            var hide = Map.of(
                    "type",
                    "HIDE_TOKEN",
                    "token",
                    token,
                    "hidden",
                    false,
                    "version",
                    seen.getLast().get("version").asInt());
            assertThat(screen.ask("/app/campaigns/" + table.id() + "/maps/" + map, hide)
                            .get("done")
                            .asBoolean())
                    .isTrue();
            var known = player.hears("TOKEN").get("token");
            assertThat(known.at("/creature/name").asString()).isEqualTo("Dragón rojo adulto");
            assertThat(known.at("/creature/emblem/drawing").asString()).isEqualTo("spiked-dragon-head");
            assertThat(known.at("/creature").has("sheet")).isFalse();
            // From the first word to the last one.
            assertThat(player.everything())
                    .doesNotContain("goblin", "nature", "powers", "Aliento", "armorClass", "encounter", "ENCOUNTER")
                    .doesNotContain(monster("Adult Red Dragon"))
                    // How much health it has. Some identifiers have these figures inside.
                    .doesNotContainPattern("\\b256\\b");
        }
    }

    @Test
    void whatTheDragonHasSpentComesBackWithItsTurn() throws Exception {
        Maps.show(dm, table.id(), map).andExpect(status().isNoContent());
        var arrival = arrival(monster("Adult Red Dragon"), 5);
        bring(dm, "MONSTER", false, List.of(arrival)).andExpect(status().isNoContent());
        try (var screen = Device.of(dm, port).enter(table.id());
                var player = Device.of(table.player(), port).enter(table.id())) {
            var combat = "/app/campaigns/" + table.id() + "/maps/" + map + "/combat";
            var token = arrival.get("token");
            screen.ask(combat, Map.of("type", "JOIN_COMBAT", "tokens", List.of(token)));
            screen.ask(combat, Map.of("type", "NEXT_TURN", "round", 0));
            var legendary = placeOf("LEGENDARY_ACTIONS");
            assertThat(screen.ask(combat, Map.of("type", "USE_POWER", "token", token, "power", legendary, "used", 3))
                            .get("done")
                            .asBoolean())
                    .isTrue();
            assertThat(spent(legendary)).isEqualTo(3);
            // A player cannot even try.
            assertThat(player.ask(combat, Map.of("type", "USE_POWER", "token", token, "power", 0, "used", 0))
                            .get("done")
                            .asBoolean())
                    .isFalse();

            screen.ask(combat, Map.of("type", "NEXT_TURN", "token", token, "round", 1));

            assertThat(spent(legendary)).isZero();
            assertThat(player.everything()).doesNotContain("LEGENDARY");
        }
    }

    private JsonNode powers() throws Exception {
        String seen =
                dm.get(campaign + "/maps/" + map).andReturn().getResponse().getContentAsString();
        return tools.jackson.databind.json.JsonMapper.shared()
                .readTree(seen)
                .at("/tokens/0/creature/sheet/secrets/nature/powers");
    }

    private int placeOf(String what) throws Exception {
        var powers = powers();
        for (var place = 0; place < powers.size(); place++) {
            if (powers.get(place).get("kind").asString().equals(what)) {
                return place;
            }
        }
        throw new AssertionError("It does not have " + what);
    }

    private int spent(int place) throws Exception {
        return powers().get(place).get("used").asInt();
    }

    @Test
    void somebodyOfTheStoryFightsWithTheirOwnFace() throws Exception {
        var elvira = Stories.addPage(dm, table.id(), "PERSON", "Elvira, la farera");
        dm.post(encounter() + "/enemies", Map.of("id", UUID.randomUUID(), "kind", "PERSON", "who", elvira))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.reason").value("WITHOUT_A_SHEET"));
        String face = JsonPath.read(
                dm.upload(campaign + "/token-images", Map.of("image", Pictures.webp()), Map.of("name", "Elvira"))
                        .andReturn()
                        .getResponse()
                        .getContentAsString(),
                "$.id");
        dm.put(Stories.page(table.id(), elvira) + "/face", Map.of("image", face))
                .andExpect(status().isNoContent());
        dm.put(Stories.page(table.id(), elvira) + "/sheet", Map.of("monster", monster("Assassin")))
                .andExpect(status().isNoContent());

        var enemy = addEnemy("PERSON", elvira);
        dm.get(encounter())
                .andExpect(jsonPath("$.enemies[0].name").value("Elvira, la farera"))
                .andExpect(jsonPath("$.enemies[0].monsterName").value("Asesino"))
                .andExpect(jsonPath("$.enemies[0].face").value(face));
        bring(dm, "ENEMY", true, List.of(arrival(enemy, 5))).andExpect(status().isNoContent());
        bring(dm, "PERSON", true, List.of(arrival(elvira, 8))).andExpect(status().isNoContent());

        dm.get(campaign + "/maps/" + map)
                .andExpect(jsonPath(
                        "$.tokens[*].creature.name", containsInAnyOrder("Elvira, la farera", "Elvira, la farera 2")))
                .andExpect(jsonPath("$.tokens[*].creature.image", contains(face, face)));
    }

    @Test
    void anOwnMonsterTakesACopyOfItsFaceAndLeavesTheEncountersWhenItIsDeleted() throws Exception {
        String sheet = dm.get(campaign + "/catalogue/" + goblin)
                .andReturn()
                .getResponse()
                .getContentAsString();
        var mine = UUID.randomUUID();
        var body = Map.of("id", mine, "name", "Goblin tuerto", "monster", JsonPath.read(sheet, "$.monster"));
        dm.post(campaign + "/monsters", body).andExpect(status().isNoContent());
        dm.upload(campaign + "/monsters/" + mine + "/face", Map.of("image", Pictures.webp()), Map.of())
                .andExpect(status().isCreated());
        var enemy = addEnemy("MONSTER", mine);
        Maps.show(dm, table.id(), map).andExpect(status().isNoContent());
        bring(dm, "ENEMY", false, List.of(arrival(enemy, 3), arrival(enemy, 6))).andExpect(status().isNoContent());

        String seen = table.player()
                .get(campaign + "/maps/" + map)
                .andReturn()
                .getResponse()
                .getContentAsString();
        List<String> images = JsonPath.read(seen, "$.tokens[*].creature.image");
        // Both have the same one, and a player can see it because it is one of the campaign.
        assertThat(images).hasSize(2).first().isEqualTo(images.getLast());
        table.player().get("/api/v1/images/" + images.getFirst()).andExpect(status().isOk());

        dm.delete(campaign + "/monsters/" + mine).andExpect(status().isNoContent());
        dm.get(encounter()).andExpect(jsonPath("$.enemies", hasSize(0)));
        table.player().get("/api/v1/images/" + images.getFirst()).andExpect(status().isOk());
        dm.get(campaign + "/maps/" + map).andExpect(jsonPath("$.tokens", hasSize(2)));
    }
}
