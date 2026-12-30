package io.github.aldepe.taverna.tabletop;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import io.github.aldepe.taverna.Campaigns;
import io.github.aldepe.taverna.Campaigns.Table;
import io.github.aldepe.taverna.IntegrationTest;
import io.github.aldepe.taverna.live.Device;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.Executors;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.web.servlet.ResultActions;
import tools.jackson.databind.JsonNode;

@IntegrationTest
class LiveCombatTest {

    @Autowired
    Campaigns campaigns;

    @LocalServerPort
    int port;

    private Table table;
    private String map;
    private Device dm;
    private Device player;
    private UUID aldric;
    private UUID goblin;

    @BeforeEach
    void aCharacterAndAMonsterOnTheTable() throws Exception {
        table = campaigns.withAPlayer();
        map = Maps.add(table.dm(), table.id(), "La costa");
        Maps.show(table.dm(), table.id(), map).andExpect(status().isNoContent());
        dm = Device.of(table.dm(), port).enter(table.id());
        player = Device.of(table.player(), port).enter(table.id());
        aldric = put("Sir Aldric", table.player().id.value(), 44, false);
        goblin = put("Trasgo", null, 20, false);
        for (var device : List.of(dm, player)) {
            device.hears("TOKEN");
            device.hears("TOKEN");
        }
    }

    @AfterEach
    void everybodyGoes() {
        dm.close();
        player.close();
    }

    /** What this phase promises: a whole combat from the map, and everybody sees it change. */
    @Test
    void aCombatFromTheBeginningToTheEnd() throws Exception {
        assertDone(dm, Map.of("type", "JOIN_COMBAT", "tokens", List.of(aldric, goblin)));
        var begun = player.hears("COMBAT").get("combat");
        assertThat(begun.get("round").asInt()).isZero();
        assertThat(begun.has("playing")).isFalse();
        // The monster has rolled, and the character waits for the player.
        assertThat(begun.at("/fighters/0/token").asString()).isEqualTo(goblin.toString());
        assertThat(begun.at("/fighters/0/initiative").asInt()).isBetween(3, 22);
        assertThat(begun.at("/fighters/1").has("initiative")).isFalse();

        assertDone(player, Map.of("type", "WRITE_INITIATIVE", "token", aldric, "value", 30));
        player.hears("COMBAT");
        assertDone(dm, Map.of("type", "NEXT_TURN", "round", 0));
        assertThat(player.hears("COMBAT").at("/combat/playing").asString()).isEqualTo(aldric.toString());

        assertDone(dm, strike("HURT", 12, UUID.randomUUID(), goblin));
        var seen = player.hears("TOKEN");
        assertThat(seen.at("/token/creature/health/type").asString()).isEqualTo("WORD");
        assertThat(seen.at("/token/creature/health/wounds").asString()).isEqualTo("BLOODIED");
        assertThat(seen.at("/blow/kind").asString()).isEqualTo("HURT");
        assertThat(seen.get("blow").has("amount")).isFalse();
        for (var i = 0; i < 3; i++) {
            dm.hears("COMBAT");
        }
        var known = dm.hears("TOKEN");
        assertThat(known.at("/token/creature/health").toString())
                .isEqualTo("{\"type\":\"NUMBERS\",\"max\":20,\"current\":8,\"temporary\":0}");
        assertThat(known.at("/blow/amount").asInt()).isEqualTo(12);

        assertDone(dm, putState(goblin, "POISONED", 1, 1));
        assertThat(player.hears("TOKEN").at("/token/creature/states").toString())
                .isEqualTo("[{\"condition\":\"POISONED\",\"level\":1,\"lastRound\":1}]");
        assertDone(player, Map.of("type", "NEXT_TURN", "token", aldric, "round", 1));
        assertThat(player.hears("COMBAT").at("/combat/playing").asString()).isEqualTo(goblin.toString());
        assertDone(dm, Map.of("type", "NEXT_TURN", "token", goblin, "round", 1));
        assertThat(player.hears("COMBAT").at("/combat/round").asInt()).isEqualTo(2);
        // The poison was for one turn.
        assertThat(player.hears("TOKEN").at("/token/creature/states")).isEmpty();

        assertDone(dm, strike("HURT", 8, UUID.randomUUID(), goblin));
        assertThat(player.hears("TOKEN").at("/token/creature/fallen").asBoolean())
                .isTrue();
        look().andExpect(jsonPath("$.combat.round").value(2))
                .andExpect(jsonPath("$.combat.playing").value(aldric.toString()))
                .andExpect(jsonPath("$.combat.fighters[*].token", contains(aldric.toString(), goblin.toString())));

        assertDone(dm, Map.of("type", "END_COMBAT"));
        assertThat(player.hears("COMBAT").has("combat")).isFalse();
        look().andExpect(jsonPath("$.combat").doesNotExist());
    }

    @Test
    void somebodyHiddenFightsWithoutLeavingATrace() throws Exception {
        var assassin = put("Asesina", null, 78, true);
        assertDone(dm, Map.of("type", "JOIN_COMBAT", "tokens", List.of(aldric, assassin)));
        assertDone(dm, Map.of("type", "WRITE_INITIATIVE", "token", assassin, "value", 30));
        assertDone(dm, Map.of("type", "WRITE_INITIATIVE", "token", aldric, "value", 20));
        assertDone(dm, Map.of("type", "NEXT_TURN", "round", 0));
        assertDone(dm, strike("HURT", 12, UUID.randomUUID(), assassin));
        assertDone(dm, putState(assassin, "INVISIBLE", 1, 3));
        assertDone(dm, Map.of("type", "WRITE_NOTES", "token", aldric, "notes", "La asesina va a por él"));

        assertDone(dm, Map.of("type", "POINT", "x", 1, "y", 1));
        // It begins, and Sir Aldric has an initiative. That is all.
        player.hears("COMBAT");
        player.hears("COMBAT");
        player.hears("POINTED");
        assertThat(player.everything())
                .doesNotContain(assassin.toString())
                .doesNotContain("sesina")
                .doesNotContain("notes")
                .doesNotContain("secrets");
        // They only know that a combat is about to begin.
        look().andExpect(jsonPath("$.combat.round").value(0))
                .andExpect(jsonPath("$.combat.fighters", hasSize(1)))
                .andExpect(jsonPath("$.tokens", hasSize(2)))
                .andExpect(jsonPath("$.tokens[*].creature.sheet.secrets").doesNotExist());
    }

    @Test
    void aPlayerOnlyTouchesWhatIsTheirs() throws Exception {
        assertDone(player, strike("HURT", 5, UUID.randomUUID(), aldric));
        assertRefused(strike("HURT", 5, UUID.randomUUID(), goblin), "NOT_YOUR_TOKEN");
        assertRefused(putState(goblin, "PRONE", 1, null), "NOT_YOUR_TOKEN");
        assertRefused(Map.of("type", "JOIN_COMBAT", "tokens", List.of(aldric)), "ONLY_THE_DM");
        assertRefused(Map.of("type", "END_COMBAT"), "ONLY_THE_DM");
        assertRefused(Map.of("type", "NEXT_TURN", "round", 0), "NOT_YOUR_TURN");
        assertDone(dm, Map.of("type", "JOIN_COMBAT", "tokens", List.of(aldric, goblin)));
        assertRefused(Map.of("type", "WRITE_INITIATIVE", "token", goblin, "value", 1), "NOT_YOUR_TOKEN");
        assertRefused(Map.of("type", "PREVIOUS_TURN", "round", 0), "ONLY_THE_DM");
        assertThat(tell(player, "", Map.of("type", "WRITE_NOTES", "token", aldric, "notes", "x"))
                        .get("reason")
                        .asString())
                .isEqualTo("ONLY_THE_DM");
        assertThat(tell(player, "", numbers(aldric, 60, 0)).get("done").asBoolean())
                .isTrue();
        assertThat(tell(player, "", numbers(goblin, 1, 0)).get("reason").asString())
                .isEqualTo("NOT_YOUR_TOKEN");
    }

    /** The DM and the player press at once, again and again. Each blow counts once, and each turn ends once. */
    @Test
    void whatTwoPeopleDoAtOnceIsNeitherLostNorDoneTwice() throws Exception {
        assertDone(dm, Map.of("type", "JOIN_COMBAT", "tokens", List.of(aldric, goblin)));
        assertDone(dm, Map.of("type", "WRITE_INITIATIVE", "token", aldric, "value", 30));
        assertDone(dm, Map.of("type", "NEXT_TURN", "round", 0));

        for (var round = 1; round <= 10; round++) {
            var end = Map.of("type", "NEXT_TURN", "token", aldric, "round", round);
            atTheSameTime(
                    () -> ask(dm, end),
                    () -> ask(player, end),
                    () -> ask(dm, strike("HURT", 1, UUID.randomUUID(), aldric)),
                    () -> ask(player, strike("HURT", 1, UUID.randomUUID(), aldric)));
            assertDone(dm, Map.of("type", "NEXT_TURN", "token", goblin, "round", round));
        }

        look().andExpect(jsonPath("$.combat.round").value(11))
                .andExpect(jsonPath("$.combat.playing").value(aldric.toString()))
                .andExpect(jsonPath("$.tokens[?(@.creature.name == 'Sir Aldric')].creature.health.current")
                        .value(24));
    }

    @Test
    void theSameBlowTwiceIsOneBlowAndUndoingItTwiceToo() throws Exception {
        var blow = UUID.randomUUID();
        assertDone(dm, strike("HURT", 12, blow, goblin));
        assertDone(dm, strike("HURT", 12, blow, goblin));
        assertThat(healthOf(goblin)).isEqualTo(8);

        assertDone(dm, Map.of("type", "UNDO_BLOWS", "blows", List.of(blow)));
        assertDone(dm, Map.of("type", "UNDO_BLOWS", "blows", List.of(blow)));
        assertThat(healthOf(goblin)).isEqualTo(20);
    }

    @Test
    void theSheetIsSavedAndEachOneGetsTheirPart() throws Exception {
        tell(dm, "", numbers(goblin, 25, 0));
        tell(dm, "", Map.of("type", "WRITE_NOTES", "token", goblin, "notes", "Lleva la llave"));
        tell(dm, "", Map.of("type", "SHOW_HEALTH", "token", goblin, "shown", "NUMBERS"));
        assertDone(dm, putState(goblin, "PRONE", 1, null));
        assertDone(dm, putState(goblin, "EXHAUSTION", 3, null));
        assertDone(dm, Map.of("type", "TAKE_STATE_AWAY", "token", goblin, "condition", "PRONE"));

        var dmSees = "$.tokens[?(@.id == '" + goblin + "')].creature";
        table.dm()
                .get(Maps.address(table.id()) + "/" + map)
                .andExpect(jsonPath(dmSees + ".health.max").value(25))
                .andExpect(jsonPath(dmSees + ".sheet.armorClass").value(15))
                .andExpect(jsonPath(dmSees + ".sheet.speed").value("9 m"))
                .andExpect(jsonPath(dmSees + ".sheet.secrets.notes").value("Lleva la llave"))
                .andExpect(jsonPath(dmSees + ".sheet.secrets.shown").value("NUMBERS"))
                .andExpect(jsonPath(dmSees + ".states[*].condition").value("EXHAUSTION"))
                .andExpect(jsonPath(dmSees + ".states[*].level").value(3));
        look().andExpect(jsonPath(dmSees + ".health.max").value(25))
                .andExpect(jsonPath(dmSees + ".sheet").doesNotExist());
    }

    @Test
    void theDmChangesWhatThePlayersSeeOfTheHealth() throws Exception {
        assertDone(dm, strike("HURT", 5, UUID.randomUUID(), goblin));
        player.hears("TOKEN");

        table.player()
                .put(health(), Map.of("enemies", "NUMBERS", "companions", "NUMBERS"))
                .andExpect(status().isForbidden());
        table.dm()
                .put(health(), Map.of("enemies", "BAR", "companions", "NUMBERS"))
                .andExpect(status().isNoContent());

        assertThat(player.hears("TABLE").at("/healthShown/enemies").asString()).isEqualTo("BAR");
        assertThat(player.hears("TOKEN").at("/token/creature/health").toString())
                .isEqualTo("{\"type\":\"BAR\",\"part\":75}");
        table.player()
                .get("/api/v1/campaigns/" + table.id() + "/table")
                .andExpect(jsonPath("$.healthShown.companions").value("NUMBERS"));
        table.dm().put(health(), Map.of("enemies", "BAR")).andExpect(status().isBadRequest());
    }

    private Map<String, Object> roll(String kind, Object more) {
        var body = new HashMap<String, Object>(Map.of(
                "id",
                UUID.randomUUID(),
                "kind",
                kind,
                "label",
                "Cimitarra",
                "edge",
                "NONE",
                "critical",
                false,
                "secret",
                false,
                "target",
                aldric));
        ((Map<?, ?>) more).forEach((name, value) -> body.put(name.toString(), value));
        return body;
    }

    private String rollsOf(UUID token) {
        return Maps.address(table.id()) + "/" + map + "/tokens/" + token + "/rolls";
    }

    @Test
    void theDmAttacksAndDecidesHowMuchOfTheDamage() throws Exception {
        table.dm()
                .post(rollsOf(goblin), roll("ATTACK", Map.of("bonus", 4, "byHand", List.of(8))))
                .andExpect(status().isNoContent());
        assertThat(player.hears("ROLL").at("/roll/aim/outcome").asString()).isEqualTo("MISS");
        table.dm()
                .post(rollsOf(goblin), roll("ATTACK", Map.of("bonus", 4, "byHand", List.of(9))))
                .andExpect(status().isNoContent());
        var attack = player.hears("ROLL").get("roll");
        assertThat(attack.get("name").asString()).isEqualTo("Trasgo");
        assertThat(attack.get("total").asInt()).isEqualTo(13);
        assertThat(attack.at("/aim/outcome").asString()).isEqualTo("HIT");
        // What their armour class is stays in the server, although this time it is their own.
        assertThat(attack.toString()).doesNotContain("armor");

        var damage = roll(
                "DAMAGE",
                Map.of(
                        "pieces", List.of(Map.of("type", "cortante", "formula", "1d6+2")),
                        "critical", true,
                        "byHand", List.of(9)));
        table.dm().post(rollsOf(goblin), damage).andExpect(status().isNoContent());
        var hit = player.hears("ROLL").get("roll");
        assertThat(hit.get("formulas").toString()).isEqualTo("[\"2d6+2\"]");
        assertThat(hit.at("/aim/settled").asBoolean()).isFalse();

        var portion = "/api/v1/campaigns/" + table.id() + "/rolls/" + damage.get("id") + "/portion";
        table.dm().put(portion, Map.of("portion", "HALF")).andExpect(status().isNoContent());
        var struck = player.hears("TOKEN");
        assertThat(struck.at("/blow/amount").asInt()).isEqualTo(5);
        assertThat(struck.at("/token/creature/health/current").asInt()).isEqualTo(39);
        var settled = player.hears("ROLL_SETTLED").get("roll");
        assertThat(settled.at("/aim/settled").asBoolean()).isTrue();
        assertThat(settled.get("aim").has("portion"))
                .as("how much is for the DM")
                .isFalse();
    }

    @Test
    void aPlayerDoesNotRollForTheMonsters() throws Exception {
        table.player()
                .post(rollsOf(goblin), roll("ATTACK", Map.of("bonus", 4)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.reason").value("NOT_YOUR_TOKEN"));
        table.player()
                .post(rollsOf(aldric), roll("DAMAGE", Map.of("target", goblin)))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.reason").value("ROLL_NOT_VALID"));
        table.player()
                .post(
                        rollsOf(aldric),
                        roll("DAMAGE", Map.of("target", goblin, "pieces", List.of(Map.of("formula", "1000d6")))))
                .andExpect(status().isUnprocessableContent());
        var damage = roll("DAMAGE", Map.of("target", goblin, "pieces", List.of(Map.of("formula", "1d8"))));
        table.player().post(rollsOf(aldric), damage).andExpect(status().isNoContent());
        // And they do not decide what it does either.
        table.player()
                .put(
                        "/api/v1/campaigns/" + table.id() + "/rolls/" + damage.get("id") + "/portion",
                        Map.of("portion", "ALL"))
                .andExpect(status().isForbidden());
    }

    @Test
    void aCharacterWaitsForTheNextMap() throws Exception {
        var characters = "/api/v1/campaigns/" + table.id() + "/characters";
        assertDone(player, strike("HURT", 10, UUID.randomUUID(), aldric));
        tell(dm, "", Map.of("type", "REMOVE_TOKEN", "token", aldric));
        tell(dm, "", Map.of("type", "REMOVE_TOKEN", "token", goblin));

        // Everybody knows who their companions are, and how they are as the table says.
        var lucia = campaigns.join(table.id(), "Lucía");
        lucia.get(characters)
                .andExpect(jsonPath("$.characters[0].name").value("Sir Aldric"))
                .andExpect(jsonPath("$.characters[0].health.wounds").value("HURT"))
                .andExpect(jsonPath("$.characters[0].health.current").doesNotExist())
                .andExpect(jsonPath("$.characters[0].sheet").doesNotExist());
        table.player()
                .get(characters)
                .andExpect(jsonPath("$.characters[0].health.current").value(34));
        var waiting = table.dm()
                .get(characters)
                .andExpect(jsonPath("$.characters", hasSize(1)))
                .andExpect(jsonPath("$.characters[0].name").value("Sir Aldric"))
                .andExpect(jsonPath("$.characters[0].health.current").value(34))
                .andReturn()
                .getResponse()
                .getContentAsString();
        String id = JsonPath.read(waiting, "$.characters[0].id");

        // Whatever comes with it does not matter: it is already in the campaign.
        var creature = Maps.creature("Otro", null);
        creature.put("id", id);
        var again = UUID.randomUUID();
        assertThat(tell(dm, "", Maps.token(again, creature, false)).get("done").asBoolean())
                .isTrue();
        assertThat(healthOf(again)).isEqualTo(34);
        assertThat(tell(dm, "", Maps.token(UUID.randomUUID(), creature, false))
                        .get("reason")
                        .asString())
                .isEqualTo("CREATURE_ALREADY_HERE");

        table.player().delete(characters + "/" + id).andExpect(status().isForbidden());
        table.dm().delete(characters + "/" + id).andExpect(status().isNoContent());
        table.dm().get(characters).andExpect(jsonPath("$.characters", hasSize(0)));
        look().andExpect(jsonPath("$.tokens", hasSize(0)));
    }

    @Test
    void whatMakesNoSenseIsRefused() throws Exception {
        for (var nonsense : List.of(
                Map.of("type", "DANCE"),
                Map.of("type", "JOIN_COMBAT"),
                Map.of("type", "STRIKE", "kind", "HURT", "amount", 5, "targets", List.of()),
                Map.of("type", "STRIKE", "kind", "KILL", "amount", 5, "targets", List.of()),
                Map.of("type", "PUT_STATE", "token", goblin, "condition", "HUNGRY", "level", 1),
                strike("HURT", -5, UUID.randomUUID(), goblin),
                putState(goblin, "PRONE", 9, null),
                putState(goblin, "PRONE", 1, 5))) {
            var answer = ask(dm, nonsense);
            assertThat(answer.get("done").asBoolean()).as("%s", nonsense).isFalse();
            assertThat(answer.toString()).doesNotContain("Exception").doesNotContain("springframework");
        }
        assertThat(healthOf(goblin)).isEqualTo(20);
    }

    private String health() {
        return "/api/v1/campaigns/" + table.id() + "/table/health";
    }

    /** As the player sees it. */
    private ResultActions look() throws Exception {
        return table.player().get(Maps.address(table.id()) + "/" + map);
    }

    private int healthOf(UUID token) throws Exception {
        var seen = table.dm()
                .get(Maps.address(table.id()) + "/" + map)
                .andReturn()
                .getResponse()
                .getContentAsString();
        List<Integer> health = JsonPath.read(seen, "$.tokens[?(@.id == '" + token + "')].creature.health.current");
        return health.getFirst();
    }

    private JsonNode tell(Device who, String what, Object command) throws Exception {
        return who.ask("/app/campaigns/" + table.id() + "/maps/" + map + what, command);
    }

    private JsonNode ask(Device who, Object command) throws Exception {
        return tell(who, "/combat", command);
    }

    private void assertDone(Device who, Object command) throws Exception {
        var toTheTable = command instanceof Map<?, ?> it
                && List.of("PUT_TOKEN", "POINT", "WRITE_NOTES").contains(it.get("type"));
        var answer = tell(who, toTheTable ? "" : "/combat", command);
        assertThat(answer.get("done").asBoolean()).as("%s: %s", command, answer).isTrue();
    }

    private void assertRefused(Object command, String reason) throws Exception {
        assertThat(ask(player, command).get("reason").asString()).isEqualTo(reason);
    }

    private UUID put(String name, UUID owner, int points, boolean hidden) throws Exception {
        var id = UUID.randomUUID();
        var creature = Maps.creature(name, owner);
        creature.put("health", Map.of("type", "NUMBERS", "max", points, "current", points, "temporary", 0));
        creature.put("sheet", Map.of("version", 0, "armorClass", 13, "initiativeBonus", 2, "speed", "9 m"));
        assertDone(dm, Maps.token(id, creature, hidden));
        return id;
    }

    private static Map<String, Object> strike(String kind, int amount, UUID blow, UUID token) {
        var target = Map.of("blow", blow, "token", token, "half", false);
        return Map.of("type", "STRIKE", "kind", kind, "amount", amount, "targets", List.of(target));
    }

    private static Map<String, Object> putState(UUID token, String condition, int level, Integer rounds) {
        var state = new HashMap<String, Object>(
                Map.of("type", "PUT_STATE", "token", token, "condition", condition, "level", level));
        state.put("rounds", rounds);
        return state;
    }

    private static Map<String, Object> numbers(UUID token, int maxHealth, int version) {
        return Map.of(
                "type",
                "WRITE_NUMBERS",
                "token",
                token,
                "maxHealth",
                maxHealth,
                "armorClass",
                15,
                "initiativeBonus",
                2,
                "speed",
                "9 m",
                "version",
                version);
    }

    @SafeVarargs
    private static <T> void atTheSameTime(Callable<T>... actions) throws Exception {
        try (var threads = Executors.newFixedThreadPool(actions.length)) {
            for (var result : threads.invokeAll(List.of(actions))) {
                result.get();
            }
        }
    }
}
