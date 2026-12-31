package io.github.aldepe.taverna.tabletop;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import io.github.aldepe.taverna.Campaigns;
import io.github.aldepe.taverna.Campaigns.Table;
import io.github.aldepe.taverna.IntegrationTest;
import io.github.aldepe.taverna.images.Pictures;
import io.github.aldepe.taverna.live.Device;
import jakarta.persistence.EntityManagerFactory;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.Executors;
import org.hibernate.SessionFactory;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.web.server.LocalServerPort;
import tools.jackson.databind.JsonNode;

/** Several people around the same map, each with a real connection. */
@IntegrationTest
class LiveTableTest {

    @Autowired
    Campaigns campaigns;

    @Autowired
    EntityManagerFactory entities;

    @LocalServerPort
    int port;

    private Table table;
    private String map;
    private Device dm;
    private Device player;

    @BeforeEach
    void aMapOnTheTable() throws Exception {
        table = campaigns.withAPlayer();
        map = Maps.add(table.dm(), table.id(), "La costa");
        Maps.show(table.dm(), table.id(), map).andExpect(status().isNoContent());
        dm = Device.of(table.dm(), port).enter(table.id());
        player = Device.of(table.player(), port).enter(table.id());
    }

    @AfterEach
    void everybodyGoes() {
        dm.close();
        player.close();
    }

    /** The heart of this phase: what one does, the others see without asking, and it is still there tomorrow. */
    @Test
    void whatOneDoesTheOthersSeeAndItStays() throws Exception {
        var aldric = put(dm, "Sir Aldric", table.player().id.value(), false);
        assertThat(player.hears("TOKEN").at("/token/creature/name").asString()).isEqualTo("Sir Aldric");
        dm.hears("TOKEN");

        assertDone(player, Map.of("type", "MOVE_TOKEN", "token", aldric, "x", 30.5, "y", 12, "version", 0));
        var seen = dm.hears("TOKEN");
        assertThat(seen.at("/token/x").asDouble()).isEqualTo(30.5);
        assertThat(seen.get("by").asString()).isEqualTo(table.player().id.toString());

        var line = UUID.randomUUID();
        assertDone(player, drawing(line, "LINE", List.of(1, 2, 3.5, 4)));
        assertThat(dm.hears("DRAWING").at("/drawing/points").toString()).isEqualTo("[1.0,2.0,3.5,4.0]");

        table.dm()
                .get(Maps.address(table.id()) + "/" + map)
                .andExpect(jsonPath("$.tokens[0].x").value(30.5))
                .andExpect(jsonPath("$.tokens[0].version").value(1))
                .andExpect(jsonPath("$.drawings[0].id").value(line.toString()))
                .andExpect(
                        jsonPath("$.drawings[0].author").value(table.player().id.toString()));
    }

    /**
     * The changes of a campaign wait for each other, so what one of them asks the database is what everybody else waits.
     * With eight people moving at once, it is noticed.
     */
    @Test
    void takingAndMovingAskOnlyForWhatTheyNeed() throws Exception {
        var aldric = put(dm, "Sir Aldric", null, false);
        var statistics = entities.unwrap(SessionFactory.class).getStatistics();
        statistics.setStatisticsEnabled(true);
        try {
            statistics.clear();
            assertDone(dm, Map.of("type", "TAKE_TOKEN", "token", aldric));
            assertThat(statistics.getPrepareStatementCount()).as("taking it").isLessThanOrEqualTo(5);

            statistics.clear();
            assertDone(dm, Map.of("type", "MOVE_TOKEN", "token", aldric, "x", 30, "y", 12, "version", 0));
            assertThat(statistics.getPrepareStatementCount()).as("moving it").isLessThanOrEqualTo(8);
        } finally {
            statistics.setStatisticsEnabled(false);
        }
    }

    @Test
    void aHiddenTokenLeavesNoTraceInWhatAPlayerReceives() throws Exception {
        var image = upload("Dragón rojo antiguo");
        var dragon = UUID.randomUUID();
        var creature = Maps.creature("Dragón rojo", null);
        creature.put("image", image);
        assertDone(dm, Maps.token(dragon, creature, true));
        assertDone(dm, Map.of("type", "TAKE_TOKEN", "token", dragon));
        dm.tell(commands(), Map.of("type", "CARRY_TOKEN", "token", dragon, "x", 9, "y", 9));
        assertDone(dm, Map.of("type", "MOVE_TOKEN", "token", dragon, "x", 20, "y", 20, "version", 0));

        // What comes after it has arrived, so nothing else was on its way.
        assertDone(dm, Map.of("type", "POINT", "x", 1, "y", 1));
        player.hears("POINTED");
        assertThat(player.everything()).doesNotContain(dragon.toString()).doesNotContain("Drag");
        table.player().get(Maps.address(table.id()) + "/" + map).andExpect(jsonPath("$.tokens", hasSize(0)));
        table.player().get("/api/v1/images/" + image).andExpect(status().isNotFound());
        assertThat(ask(player, Map.of("type", "TAKE_TOKEN", "token", dragon))
                        .get("reason")
                        .asString())
                .isEqualTo("TOKEN_NOT_FOUND");

        assertDone(dm, hide(dragon, false, 1));
        assertThat(player.hears("TOKEN").at("/token/x").asDouble()).isEqualTo(20);
        table.player().get("/api/v1/images/" + image).andExpect(status().isOk());

        assertDone(dm, hide(dragon, true, 2));
        assertThat(player.hears("TOKEN_GONE").get("token").asString()).isEqualTo(dragon.toString());
        table.player().get("/api/v1/images/" + image).andExpect(status().isNotFound());
    }

    @Test
    void changingTheMapTakesEverybodyToIt() throws Exception {
        var cave = Maps.add(table.dm(), table.id(), "La cueva");
        // Getting it ready while the others play in the first one.
        dm.ask("/app/campaigns/" + table.id() + "/maps/" + cave, Maps.token(UUID.randomUUID(), "Trasgo", null, false));
        assertThat(dm.hears("TOKEN").get("map").asString()).isEqualTo(cave);

        Maps.show(table.dm(), table.id(), cave);

        assertThat(player.hears("TABLE").get("map").asString()).isEqualTo(cave);
        assertThat(player.everything()).doesNotContain("Trasgo");
        table.player().get(Maps.address(table.id()) + "/" + cave).andExpect(jsonPath("$.tokens", hasSize(1)));
        table.player().get(Maps.address(table.id()) + "/" + map).andExpect(status().isNotFound());
        assertThat(ask(player, Map.of("type", "POINT", "x", 1, "y", 1))
                        .get("reason")
                        .asString())
                .isEqualTo("MAP_NOT_FOUND");
    }

    @Test
    void ifTwoPeopleTakeTheSameTokenOnlyOneHasIt() throws Exception {
        var aldric = put(dm, "Sir Aldric", table.player().id.value(), false);
        var take = Map.of("type", "TAKE_TOKEN", "token", aldric);

        for (var round = 0; round < 10; round++) {
            var answers = atTheSameTime(() -> ask(dm, take), () -> ask(player, take));

            assertThat(answers)
                    .filteredOn(answer -> answer.get("done").asBoolean())
                    .hasSize(1);
            assertThat(answers)
                    .filteredOn(answer -> answer.has("reason"))
                    .singleElement()
                    .satisfies(answer ->
                            assertThat(answer.get("reason").asString()).isEqualTo("TOKEN_IN_ANOTHER_HAND"));
            ask(dm, Map.of("type", "LET_GO_TOKEN", "token", aldric));
            ask(player, Map.of("type", "LET_GO_TOKEN", "token", aldric));
        }
    }

    @Test
    void whoeverLosesTheConnectionLetsGo() throws Exception {
        var aldric = put(dm, "Sir Aldric", table.player().id.value(), false);
        dm.hears("TOKEN");
        assertDone(player, Map.of("type", "TAKE_TOKEN", "token", aldric));
        player.tell(commands(), Map.of("type", "CARRY_TOKEN", "token", aldric, "x", 30, "y", 20));
        dm.hears("TOKEN_HELD");
        assertThat(dm.hears("TOKEN_HELD").get("x").asDouble()).isEqualTo(30);

        player.vanish();

        dm.hears("TOKEN_LET_GO");
        assertDone(dm, Map.of("type", "TAKE_TOKEN", "token", aldric));
        // It is where it was, because nobody put it down.
        table.dm()
                .get(Maps.address(table.id()) + "/" + map)
                .andExpect(jsonPath("$.tokens[0].x").value(5.0));
    }

    /** Three devices move three tokens as fast as they can. Each one has to hear all of it, and in the same order. */
    @Test
    void everybodyHearsTheChangesInTheSameOrder() throws Exception {
        var moves = 60;
        var tokens = new ArrayList<UUID>();
        for (var name : List.of("Uno", "Dos", "Tres")) {
            tokens.add(put(dm, name, table.player().id.value(), false));
        }
        try (var tablet = Device.of(table.player(), port).enter(table.id())) {
            for (var i = 0; i < 3; i++) {
                dm.hears("TOKEN");
                player.hears("TOKEN");
            }
            var devices = List.of(dm, player, tablet);
            List<Callable<Void>> everybody = new ArrayList<>();
            for (var i = 0; i < devices.size(); i++) {
                var device = devices.get(i);
                var token = tokens.get(i);
                everybody.add(() -> {
                    for (var step = 0; step < moves; step++) {
                        assertDone(
                                device,
                                Map.of("type", "MOVE_TOKEN", "token", token, "x", step % 40, "y", 3, "version", step));
                    }
                    return null;
                });
            }
            atTheSameTime(everybody);

            List<List<Long>> heard = new ArrayList<>();
            for (var device : devices) {
                List<Long> stamps = new ArrayList<>();
                for (var i = 0; i < moves * devices.size(); i++) {
                    stamps.add(device.hears("TOKEN").get("stamp").asLong());
                }
                heard.add(stamps);
            }
            assertThat(heard.getFirst()).isSorted().doesNotHaveDuplicates();
            assertThat(heard).allSatisfy(stamps -> assertThat(stamps).isEqualTo(heard.getFirst()));
            table.dm()
                    .get(Maps.address(table.id()) + "/" + map)
                    .andExpect(jsonPath("$.stamp").value(heard.getFirst().getLast()));
        }
    }

    @Test
    void theDmStopsThePlayersFromDrawing() throws Exception {
        table.dm()
                .put("/api/v1/campaigns/" + table.id() + "/table/drawing", Map.of("allowed", false))
                .andExpect(status().isNoContent());

        assertThat(player.hears("TABLE").get("playersDraw").asBoolean()).isFalse();
        assertThat(ask(player, drawing(UUID.randomUUID(), "LINE", List.of(1, 2, 3, 4)))
                        .get("reason")
                        .asString())
                .isEqualTo("PLAYERS_CANNOT_DRAW");
        assertDone(dm, drawing(UUID.randomUUID(), "LINE", List.of(1, 2, 3, 4)));
        player.hears("DRAWING");
    }

    @Test
    void aLongDrawingFits() throws Exception {
        assertDone(player, drawing(UUID.randomUUID(), "FREEHAND", Collections.nCopies(2000, 12.345678)));
        assertThat(dm.hears("DRAWING").at("/drawing/points")).hasSize(2000);
    }

    @Test
    void whatMakesNoSenseIsRefusedAndTheGameGoesOn() throws Exception {
        for (var nonsense : List.of(
                Map.of("type", "DANCE"),
                Map.of(),
                Map.of("type", "TAKE_TOKEN"),
                Map.of("type", "TAKE_TOKEN", "token", "not an identifier"),
                drawing(UUID.randomUUID(), "LINE", List.of()),
                drawing(UUID.randomUUID(), "LINE", List.of(1, 2, 3)),
                drawing(UUID.randomUUID(), "SCRIPT", List.of(1, 2, 3, 4)))) {
            var answer = ask(player, nonsense);
            assertThat(answer.get("done").asBoolean()).as("%s", nonsense).isFalse();
            assertThat(answer.toString()).doesNotContain("Exception").doesNotContain("springframework");
        }
        assertDone(player, Map.of("type", "POINT", "x", 1, "y", 1));
    }

    @Test
    void theTokensOfAPlayerWhoIsTakenOutStay() throws Exception {
        var aldric = put(dm, "Sir Aldric", table.player().id.value(), false);
        dm.hears("TOKEN");

        table.dm()
                .delete("/api/v1/campaigns/" + table.id() + "/players/" + table.player().id)
                .andExpect(status().isNoContent());

        assertThat(dm.hears("TOKEN").at("/token/creature/owner").isMissingNode())
                .isTrue();
        assertThat(ask(player, Map.of("type", "TAKE_TOKEN", "token", aldric))
                        .get("reason")
                        .asString())
                .isEqualTo("CAMPAIGN_NOT_FOUND");
    }

    private String commands() {
        return "/app/campaigns/" + table.id() + "/maps/" + map;
    }

    private JsonNode ask(Device who, Object command) throws Exception {
        return who.ask(commands(), command);
    }

    private void assertDone(Device who, Object command) throws Exception {
        var answer = ask(who, command);
        assertThat(answer.get("done").asBoolean()).as("%s: %s", command, answer).isTrue();
    }

    private UUID put(Device who, String name, UUID owner, boolean hidden) throws Exception {
        var id = UUID.randomUUID();
        assertDone(who, Maps.token(id, name, owner, hidden));
        return id;
    }

    private static Map<String, Object> hide(UUID token, boolean hidden, int version) {
        return Map.of("type", "HIDE_TOKEN", "token", token, "hidden", hidden, "version", version);
    }

    private static Map<String, Object> drawing(UUID id, String kind, List<? extends Number> points) {
        var drawing = new HashMap<String, Object>(Map.of(
                "type", "DRAW", "id", id, "kind", kind, "points", points, "colour", "RED", "thickness", "MEDIUM"));
        drawing.put("filled", false);
        drawing.put("hidden", false);
        return drawing;
    }

    private String upload(String name) throws Exception {
        return JsonPath.read(
                table.dm()
                        .upload(
                                "/api/v1/campaigns/" + table.id() + "/token-images",
                                Map.of("image", Pictures.webp()),
                                Map.of("name", name))
                        .andExpect(status().isCreated())
                        .andReturn()
                        .getResponse()
                        .getContentAsString(),
                "$.id");
    }

    @SafeVarargs
    private static <T> List<T> atTheSameTime(Callable<T>... actions) throws Exception {
        return atTheSameTime(List.of(actions));
    }

    private static <T> List<T> atTheSameTime(List<Callable<T>> actions) throws Exception {
        try (var threads = Executors.newFixedThreadPool(actions.size())) {
            var results = new ArrayList<T>();
            for (var result : threads.invokeAll(actions)) {
                results.add(result.get());
            }
            return results;
        }
    }
}
