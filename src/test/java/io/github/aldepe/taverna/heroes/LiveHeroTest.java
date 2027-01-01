package io.github.aldepe.taverna.heroes;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import io.github.aldepe.taverna.Campaigns;
import io.github.aldepe.taverna.Campaigns.Table;
import io.github.aldepe.taverna.IntegrationTest;
import io.github.aldepe.taverna.People.Person;
import io.github.aldepe.taverna.catalogue.application.Library;
import io.github.aldepe.taverna.catalogue.domain.EntryKind;
import io.github.aldepe.taverna.heroes.domain.Build;
import io.github.aldepe.taverna.heroes.domain.Draft;
import io.github.aldepe.taverna.heroes.infrastructure.view.BuildView;
import io.github.aldepe.taverna.live.Device;
import io.github.aldepe.taverna.tabletop.Maps;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.HttpMethod;
import org.springframework.test.web.servlet.ResultActions;
import tools.jackson.databind.JsonNode;

/** Aldric and Lía, against a goblin, with everybody connected. */
@IntegrationTest
class LiveHeroTest {

    @Autowired
    Campaigns campaigns;

    @LocalServerPort
    int port;

    private Table table;
    private Person jon;
    private Person lucia;
    private String campaign;
    private String map;
    private final UUID aldric = UUID.randomUUID();
    private final UUID lia = UUID.randomUUID();
    private final UUID knight = UUID.randomUUID();
    private final UUID wizard = UUID.randomUUID();
    private final UUID goblin = UUID.randomUUID();
    private Device dmHears;
    private Device jonHears;
    private Device luciaHears;

    @BeforeEach
    void everybodyIsAtTheTable() throws Exception {
        table = campaigns.withAPlayer();
        jon = table.player();
        lucia = campaigns.join(table.id(), "Lucía");
        campaign = "/api/v1/campaigns/" + table.id();
        table.dm().put(campaign + "/heroes/level", Map.of("level", 5)).andExpect(status().isNoContent());
        write(jon, aldric, "Sir Aldric", Draft.aldric().build());
        write(lucia, lia, "Lía", wizard());
        map = Maps.add(table.dm(), table.id(), "La costa");
        Maps.show(table.dm(), table.id(), map).andExpect(status().isNoContent());

        dmHears = Device.of(table.dm(), port).enter(table.id());
        jonHears = Device.of(jon, port).enter(table.id());
        luciaHears = Device.of(lucia, port).enter(table.id());
        put(knight, Map.of("id", aldric, "name", "x", "size", 1, "fallen", false, "states", List.of()));
        put(wizard, Map.of("id", lia, "name", "x", "size", 1, "fallen", false, "states", List.of()));
        var monster = Maps.creature("Goblin", null);
        monster.put("health", Map.of("type", "NUMBERS", "max", 30, "current", 30, "temporary", 0));
        monster.put("sheet", Map.of("version", 0, "armorClass", 15, "initiativeBonus", 2, "speed", "9 m"));
        put(goblin, monster);
        for (var device : List.of(dmHears, jonHears, luciaHears)) {
            for (var i = 0; i < 3; i++) {
                device.hears("TOKEN");
            }
        }
    }

    @AfterEach
    void theyGo() {
        dmHears.close();
        jonHears.close();
        luciaHears.close();
    }

    private static Build wizard() {
        return Draft.with(8, 14, 14, 17, 12, 10)
                .levels("Mago", 5)
                .pickEntry(EntryKind.CLASS, "Mago", "cantrips", EntryKind.SPELL, "Descarga de fuego")
                .pickEntry(
                        EntryKind.CLASS, "Mago", "spells", EntryKind.SPELL, "Bola de fuego", "Escudo", "Invisibilidad")
                .build();
    }

    private void write(Person who, UUID id, String name, Build build) throws Exception {
        who.put(
                        hero(id),
                        Map.of(
                                "name",
                                name,
                                "emblem",
                                Map.of("drawing", "winged-sword", "enamel", "GOLD"),
                                "build",
                                BuildView.of(build),
                                "version",
                                0))
                .andExpect(status().isNoContent());
    }

    private String hero(UUID id) {
        return campaign + "/heroes/" + id;
    }

    private void put(UUID token, Map<String, Object> creature) throws Exception {
        assertThat(dmHears.ask(
                                "/app/campaigns/" + table.id() + "/maps/" + map,
                                Maps.token(token, new HashMap<>(creature), false))
                        .get("done")
                        .asBoolean())
                .isTrue();
    }

    private static Map<String, Object> roll(String kind, String key, Map<String, Object> more) {
        var body =
                new HashMap<String, Object>(Map.of("id", UUID.randomUUID(), "kind", kind, "key", key, "edge", "NONE"));
        body.putAll(more);
        return body;
    }

    private ResultActions roll(Person who, UUID id, Map<String, Object> what) throws Exception {
        return who.post(hero(id) + "/rolls", what);
    }

    private String attackOf(Person who, UUID id, String name) throws Exception {
        return numbers(who, id)
                .get("attacks")
                .valueStream()
                .filter(it -> it.path("name").asString("").equals(name))
                .map(it -> it.get("key").asString())
                .findFirst()
                .orElseThrow();
    }

    private String spellOf(Person who, UUID id, String name) throws Exception {
        return numbers(who, id)
                .get("spells")
                .valueStream()
                .filter(it -> it.get("name").asString().equals(name))
                .map(it -> it.get("key").asString())
                .findFirst()
                .orElseThrow();
    }

    private static JsonNode read(Person who, String path) throws Exception {
        var answer = who.get(path).andReturn().getResponse().getContentAsString();
        return tools.jackson.databind.json.JsonMapper.shared().readTree(answer);
    }

    private JsonNode whole(Person who, UUID id) throws Exception {
        return read(who, hero(id)).get("whole");
    }

    private JsonNode numbers(Person who, UUID id) throws Exception {
        return whole(who, id).get("numbers");
    }

    /** What this phase promises: they manage their characters and fight with them, all together. */
    @Test
    void aWholeAttackFromTheSheetToTheGoblin() throws Exception {
        var sword = attackOf(jon, aldric, "Espada larga");

        roll(jon, aldric, roll("ATTACK", sword, Map.of("target", goblin, "byHand", List.of(8))))
                .andExpect(status().isNoContent());
        for (var device : List.of(dmHears, jonHears, luciaHears)) {
            var attack = device.hears("ROLL").get("roll");
            assertThat(attack.get("name").asString()).isEqualTo("Sir Aldric");
            assertThat(attack.get("label").asString()).isEqualTo("Espada larga");
            assertThat(attack.get("total").asInt()).isEqualTo(15);
            assertThat(attack.at("/aim/name").asString()).isEqualTo("Goblin");
            assertThat(attack.at("/aim/outcome").asString()).isEqualTo("HIT");
        }

        var damage = roll("DAMAGE", sword, Map.of("target", goblin, "twoHands", true, "byHand", List.of(6)));
        roll(jon, aldric, damage).andExpect(status().isNoContent());
        var waiting = dmHears.hears("ROLL").get("roll");
        assertThat(waiting.get("formulas").toString()).isEqualTo("[\"1d10+4\"]");
        assertThat(waiting.at("/pieces/0/type").asString()).isEqualTo("cortante");
        assertThat(waiting.at("/aim/settled").asBoolean()).isFalse();

        // The player proposes, and the DM decides.
        var portion = campaign + "/rolls/" + damage.get("id") + "/portion";
        jon.put(portion, Map.of("portion", "ALL")).andExpect(status().isForbidden());
        table.dm().put(portion, Map.of("portion", "ALL")).andExpect(status().isNoContent());
        assertThat(dmHears.hears("TOKEN").at("/token/creature/health/current").asInt())
                .isEqualTo(20);
        assertThat(jonHears.hears("ROLL").get("type").asString()).isEqualTo("ROLL");
        assertThat(jonHears.hears("TOKEN").at("/token/creature/health/wounds").asString())
                .isEqualTo("HURT");
    }

    @Test
    void aNaturalTwentyHitsAnybodyAndTwiceAsHard() throws Exception {
        var sword = attackOf(jon, aldric, "Espada larga");
        roll(jon, aldric, roll("ATTACK", sword, Map.of("target", goblin, "byHand", List.of(20))));
        assertThat(luciaHears.hears("ROLL").at("/roll/aim/outcome").asString()).isEqualTo("CRITICAL");
        roll(jon, aldric, roll("ATTACK", sword, Map.of("target", goblin, "byHand", List.of(1))));
        assertThat(luciaHears.hears("ROLL").at("/roll/aim/outcome").asString()).isEqualTo("FUMBLE");
        roll(jon, aldric, roll("DAMAGE", sword, Map.of("target", goblin, "critical", true)));
        assertThat(luciaHears.hears("ROLL").at("/roll/formulas/0").asString()).isEqualTo("2d8+4");
        // Nobody finds out what the goblin has on.
        assertThat(luciaHears.everything() + jonHears.everything()).doesNotContain("\"armorClass\":15");
    }

    @Test
    void theNumbersComeFromTheSheetAndNotFromWhoeverAsks() throws Exception {
        roll(jon, aldric, roll("SKILL", "ATHLETICS", Map.of("byHand", List.of(10), "bonus", 2)))
                .andExpect(status().isNoContent());
        var athletics = dmHears.hears("ROLL").get("roll");
        assertThat(athletics.get("total").asInt()).isEqualTo(19);
        assertThat(athletics.get("key").asString()).isEqualTo("ATHLETICS");
        // The mail makes noise, so there are two dice although nobody has said anything.
        roll(jon, aldric, roll("SKILL", "STEALTH", Map.of())).andExpect(status().isNoContent());
        assertThat(dmHears.hears("ROLL").at("/roll/formulas/0").asString()).isEqualTo("2d20kl1");

        for (var wrong : List.of(
                roll("SKILL", "FLYING", Map.of()),
                roll("ATTACK", UUID.randomUUID().toString(), Map.of()),
                roll("DAMAGE", "hands", Map.of("extras", List.of("Ataque furtivo"))),
                roll("HIT_DIE", "12", Map.of()),
                roll("HIT_DIE", "x", Map.of()),
                roll("EFFECT", "Furia", Map.of()),
                roll("FREE", "", Map.of()),
                roll("SAVE", "WISDOM", Map.of("secret", true)))) {
            roll(jon, aldric, wrong).andExpect(status().is4xxClientError());
        }
        jon.get(campaign + "/rolls").andExpect(jsonPath("$", hasSize(2)));
    }

    private ResultActions cast(Person who, UUID id, String spell, String payment, Map<String, Object> more)
            throws Exception {
        var body = new HashMap<String, Object>(
                Map.of("id", UUID.randomUUID(), "spell", spellOf(who, id, spell), "payment", payment, "edge", "NONE"));
        body.putAll(more);
        return who.post(hero(id) + "/casts", body);
    }

    @Test
    void aSpellIsPaidForAndRolled() throws Exception {
        cast(lucia, lia, "Bola de fuego", "SLOT", Map.of("slot", 3)).andExpect(status().isNoContent());
        var fireball = dmHears.hears("ROLL").get("roll");
        assertThat(fireball.get("formulas").toString()).isEqualTo("[\"8d6\"]");
        assertThat(fireball.at("/against/save").asString()).isEqualTo("DEXTERITY");
        assertThat(fireball.at("/against/difficulty").asInt()).isEqualTo(14);
        assertThat(fireball.at("/against/half").asBoolean()).isTrue();
        // Lucía also knows it, because it is her spell, and Jon only sees the fire.
        assertThat(luciaHears.hears("ROLL").get("roll").has("against")).isTrue();
        assertThat(jonHears.hears("ROLL").get("roll").has("against")).isFalse();
        assertThat(luciaHears.hears("HERO").at("/hero/whole/play/slots/3").asInt())
                .isEqualTo(1);
        // And he does not even find out that she has spent something.
        assertThat(jonHears.everything()).doesNotContain("HERO");

        cast(lucia, lia, "Bola de fuego", "SLOT", Map.of("slot", 3)).andExpect(status().isNoContent());
        cast(lucia, lia, "Bola de fuego", "SLOT", Map.of("slot", 3))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.reason").value("NOTHING_LEFT"));

        // A cantrip of somebody of level 5 has two dice, and it needs to hit first.
        cast(lucia, lia, "Descarga de fuego", "NOTHING", Map.of("target", goblin))
                .andExpect(status().isNoContent());
        roll(lucia, lia, roll("DAMAGE", spellOf(lucia, lia, "Descarga de fuego"), Map.of("target", goblin)))
                .andExpect(status().isNoContent());
        lucia.get(campaign + "/rolls")
                .andExpect(jsonPath("$[0].formulas[0]").value("2d10"))
                .andExpect(jsonPath("$[1].kind").value("ATTACK"))
                .andExpect(jsonPath("$[1].formulas[0]").value("1d20+6"));

        cast(lucia, lia, "Invisibilidad", "SLOT", Map.of("slot", 2)).andExpect(status().isNoContent());
        assertThat(whole(lucia, lia).at("/play/concentration/name").asString()).isEqualTo("Invisibilidad");
        lucia.get(campaign + "/rolls").andExpect(jsonPath("$", hasSize(4)));
    }

    /** A page would never ask for it, and not everybody uses the page. */
    @Test
    void nobodyPaysForASpellWithASlotThatTheyDoNotHave() throws Exception {
        cast(lucia, lia, "Bola de fuego", "SLOT", Map.of("slot", 1)).andExpect(status().is4xxClientError());
        cast(lucia, lia, "Bola de fuego", "SLOT", Map.of("slot", 9)).andExpect(status().is4xxClientError());
        assertThat(whole(lucia, lia).at("/play/slots").isEmpty()).isTrue();

        var fireball = spellOf(lucia, lia, "Bola de fuego");
        for (var slot : List.of(20, Integer.MAX_VALUE, Integer.MIN_VALUE)) {
            roll(lucia, lia, roll("DAMAGE", fireball, Map.of("slot", slot))).andExpect(status().isNoContent());
            lucia.get(campaign + "/rolls")
                    .andExpect(jsonPath("$[0].formulas[0]").value("8d6"));
        }
    }

    @Test
    void theSameSpellTwiceIsOnlyPaidForOnce() throws Exception {
        var body = Map.of(
                "id",
                UUID.randomUUID(),
                "spell",
                spellOf(lucia, lia, "Bola de fuego"),
                "payment",
                "SLOT",
                "edge",
                "NONE",
                "slot",
                3);
        lucia.post(hero(lia) + "/casts", body).andExpect(status().isNoContent());
        lucia.post(hero(lia) + "/casts", body).andExpect(status().isNoContent());

        assertThat(whole(lucia, lia).at("/play/slots/3").asInt()).isEqualTo(1);
        lucia.get(campaign + "/rolls").andExpect(jsonPath("$", hasSize(1)));
    }

    @Test
    void whatTheDmAsksForIsAnsweredWithoutKnowingAnythingElse() throws Exception {
        var request = UUID.randomUUID();
        table.dm()
                .post(
                        campaign + "/roll-requests",
                        Map.of(
                                "id",
                                request,
                                "kind",
                                "SKILL",
                                "key",
                                "PERCEPTION",
                                "label",
                                "¿Oís algo?",
                                "difficulty",
                                13,
                                "blind",
                                true,
                                "characters",
                                List.of(aldric, lia),
                                "tokens",
                                List.of()))
                .andExpect(status().isNoContent());
        var asked = jonHears.hears("REQUEST").get("request");
        assertThat(asked.get("waiting").toString()).isEqualTo("[\"" + aldric + "\"]");
        assertThat(asked.has("whole")).isFalse();
        assertThat(jonHears.everything()).doesNotContain("\"difficulty\":13");

        var answers = campaign + "/roll-requests/" + request + "/answers";
        jon.post(answers, Map.of("id", UUID.randomUUID(), "hero", lia, "edge", "NONE"))
                .andExpect(status().isNotFound());
        jon.post(answers, Map.of("id", UUID.randomUUID(), "hero", aldric, "edge", "NONE", "byHand", 14))
                .andExpect(status().isNoContent());

        // They see their dice go by, and nobody tells them what has come out.
        var mine = jonHears.hears("ROLL").get("roll");
        assertThat(mine.get("covered").asBoolean()).isTrue();
        assertThat(mine.has("total")).isFalse();
        assertThat(mine.has("pieces")).isFalse();
        assertThat(jonHears.hears("REQUEST").at("/request/waiting")).isEmpty();
        assertThat(dmHears.hears("REQUEST").at("/request/whole/asked")).hasSize(2);
        assertThat(dmHears.hears("ROLL").at("/roll/total").asInt()).isEqualTo(15);
        var result = dmHears.hears("REQUEST").at("/request/whole/asked/0");
        assertThat(result.get("total").asInt()).isEqualTo(15);
        assertThat(result.get("passed").asBoolean()).isTrue();
        // Lucía only knows about hers.
        assertThat(luciaHears.hears("REQUEST").at("/request/waiting").toString())
                .isEqualTo("[\"" + lia + "\"]");
        assertThat(luciaHears.everything()).doesNotContain("\"covered\":true");
        jon.get(campaign + "/rolls").andExpect(jsonPath("$[0].total").doesNotExist());

        jon.post(answers, Map.of("id", UUID.randomUUID(), "hero", aldric, "edge", "NONE"))
                .andExpect(status().isNotFound());
        table.dm().delete(campaign + "/roll-requests/" + request).andExpect(status().isNoContent());
        assertThat(luciaHears.hears("REQUEST_GONE").get("request").asString()).isEqualTo(request.toString());
        lucia.get(campaign + "/roll-requests").andExpect(jsonPath("$", hasSize(0)));
    }

    @Test
    void theOnesThatNobodyPlaysWithRollAtOnce() throws Exception {
        table.dm()
                .post(
                        campaign + "/roll-requests",
                        Map.of(
                                "id",
                                UUID.randomUUID(),
                                "kind",
                                "SAVE",
                                "key",
                                "DEXTERITY",
                                "difficulty",
                                14,
                                "blind",
                                false,
                                "damage",
                                Map.of("amount", 28, "type", "fuego", "half", true),
                                "characters",
                                List.of(),
                                "tokens",
                                List.of(goblin, knight)))
                .andExpect(status().isNoContent());

        var asked = dmHears.hears("REQUEST").at("/request/whole/asked");
        assertThat(asked.get(0).get("name").asString()).isEqualTo("Goblin");
        assertThat(asked.get(0).get("natural").asInt()).isBetween(1, 20);
        assertThat(asked.get(0).has("passed")).isTrue();
        assertThat(asked.get(1).has("total")).isFalse();
        assertThat(asked.get(1).get("token").asString()).isEqualTo(knight.toString());
        table.dm()
                .post(
                        campaign + "/roll-requests",
                        Map.of(
                                "id",
                                UUID.randomUUID(),
                                "kind",
                                "SAVE",
                                "key",
                                "LUCK",
                                "blind",
                                false,
                                "characters",
                                List.of(aldric),
                                "tokens",
                                List.of()))
                .andExpect(status().isUnprocessableContent());
    }

    @Test
    void aGiftIsForWhoeverGetsIt() throws Exception {
        var ring = Map.of(
                "id",
                UUID.randomUUID(),
                "name",
                "Anillo de protección",
                "count",
                1,
                "inUse",
                false,
                "attuned",
                false,
                "bonus",
                0);
        table.dm()
                .post(
                        hero(aldric) + "/gifts",
                        Map.of(
                                "things",
                                List.of(ring),
                                "purse",
                                Map.of("copper", 0, "silver", 0, "electrum", 0, "gold", 50, "platinum", 0)))
                .andExpect(status().isNoContent());

        assertThat(jonHears.hears("HERO").at("/hero/whole/build/purse/gold").asInt())
                .isEqualTo(50);
        var gift = jonHears.hears("GIFT");
        assertThat(gift.at("/things/0/name").asString()).isEqualTo("Anillo de protección");
        assertThat(luciaHears.everything()).doesNotContain("Anillo", "GIFT", "HERO");
        assertThat(whole(jon, aldric).get("version").asInt()).isEqualTo(1);
    }

    @Test
    void somebodyWhoFallsFightsAgainstDeath() throws Exception {
        jon.send(HttpMethod.PATCH, hero(aldric) + "/play", Map.of("concentration", Map.of("name", "Bendición")))
                .andExpect(status().isNoContent());
        strike("HURT", 100);
        assertThat(whole(jon, aldric).get("play").has("concentration")).isFalse();

        roll(jon, aldric, roll("DEATH", "", Map.of("byHand", List.of(12)))).andExpect(status().isNoContent());
        roll(jon, aldric, roll("DEATH", "", Map.of("byHand", List.of(9)))).andExpect(status().isNoContent());
        strike("HURT", 5);
        assertThat(whole(jon, aldric).at("/play/deathSaves").toString()).isEqualTo("{\"successes\":1,\"failures\":2}");

        roll(jon, aldric, roll("DEATH", "", Map.of("byHand", List.of(20)))).andExpect(status().isNoContent());
        assertThat(whole(jon, aldric).at("/play/deathSaves").toString()).isEqualTo("{\"successes\":0,\"failures\":0}");
        assertThat(healthOf(jon, aldric).get("current").asInt()).isEqualTo(1);

        // A cure also ends it.
        strike("HURT", 5);
        roll(jon, aldric, roll("DEATH", "", Map.of("byHand", List.of(1)))).andExpect(status().isNoContent());
        assertThat(whole(jon, aldric).at("/play/deathSaves/failures").asInt()).isEqualTo(2);
        strike("HEAL", 7);
        assertThat(whole(jon, aldric).at("/play/deathSaves/failures").asInt()).isZero();
    }

    private void strike(String kind, int amount) throws Exception {
        jon.post(
                        campaign + "/characters/" + aldric + "/blows",
                        Map.of("id", UUID.randomUUID(), "kind", kind, "amount", amount))
                .andExpect(status().isNoContent());
    }

    private JsonNode healthOf(Person who, UUID id) throws Exception {
        var all = who.get(campaign + "/characters").andReturn().getResponse().getContentAsString();
        return tools.jackson.databind.json.JsonMapper.shared()
                .readTree(all)
                .get("characters")
                .valueStream()
                .filter(it -> it.get("id").asString().equals(id.toString()))
                .map(it -> it.get("health"))
                .findFirst()
                .orElseThrow();
    }

    @Test
    void aShortRestSpendsDiceOneByOne() throws Exception {
        strike("HURT", 30);
        for (var i = 0; i < 5; i++) {
            roll(jon, aldric, roll("HIT_DIE", "10", Map.of("byHand", List.of(1))))
                    .andExpect(status().isNoContent());
        }
        roll(jon, aldric, roll("HIT_DIE", "10", Map.of()))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.reason").value("NOTHING_LEFT"));

        // Each one is a 1 and the 2 of the constitution.
        assertThat(healthOf(jon, aldric).get("current").asInt()).isEqualTo(14 + 15);
        assertThat(whole(jon, aldric).at("/play/hitDice/10").asInt()).isEqualTo(5);
    }

    @Test
    void theirInitiativeGoesToTheCombat() throws Exception {
        assertThat(dmHears.ask(
                                "/app/campaigns/" + table.id() + "/maps/" + map + "/combat",
                                Map.of("type", "JOIN_COMBAT", "tokens", List.of(knight, goblin)))
                        .get("done")
                        .asBoolean())
                .isTrue();
        luciaHears.hears("COMBAT");

        roll(jon, aldric, roll("INITIATIVE", "", Map.of("byHand", List.of(17)))).andExpect(status().isNoContent());

        assertThat(luciaHears.hears("ROLL").at("/roll/kind").asString()).isEqualTo("INITIATIVE");
        var fighters = luciaHears
                .hears("COMBAT")
                .at("/combat/fighters")
                .valueStream()
                .filter(it -> it.get("token").asString().equals(knight.toString()))
                .findFirst()
                .orElseThrow();
        assertThat(fighters.get("initiative").asInt()).isEqualTo(17);
    }

    private JsonNode combat(Map<String, Object> command) throws Exception {
        var address = "/app/campaigns/" + table.id() + "/maps/" + map + "/combat";
        assertThat(dmHears.ask(address, command).get("done").asBoolean()).isTrue();
        return read(table.dm(), campaign + "/maps/" + map).get("combat");
    }

    private JsonNode pass(JsonNode now) throws Exception {
        var command = new HashMap<String, Object>(
                Map.of("type", "NEXT_TURN", "round", now.get("round").asInt()));
        if (now.hasNonNull("playing")) {
            command.put("token", now.get("playing").asString());
        }
        return combat(command);
    }

    private void spend(String what, int times) throws Exception {
        jon.send(HttpMethod.PATCH, hero(aldric) + "/play", Map.of("used", Map.of(what, times)))
                .andExpect(status().isNoContent());
    }

    private JsonNode used() throws Exception {
        return whole(jon, aldric).at("/play/used");
    }

    @Test
    void whatTheyDoInATurnComesBackWhenTheNextOneBegins() throws Exception {
        var now = combat(Map.of("type", "JOIN_COMBAT", "tokens", List.of(knight, goblin)));
        roll(jon, aldric, roll("INITIATIVE", "", Map.of("byHand", List.of(17)))).andExpect(status().isNoContent());
        spend("turn/reaction", 1);

        now = pass(now);
        assertThat(used().isEmpty())
                .as("nobody has done anything in a new fight")
                .isTrue();

        while (!now.get("playing").asString().equals(knight.toString())) {
            now = pass(now);
        }
        spend("turn/action", 3);
        spend("turn/reaction", 1);
        spend("turn/anything", 1);
        now = pass(now);
        assertThat(used().propertyNames()).containsExactlyInAnyOrder("turn/action", "turn/reaction");
        assertThat(used().get("turn/action").asInt()).isEqualTo(1);

        now = pass(now);
        assertThat(now.get("playing").asString()).isEqualTo(knight.toString());
        assertThat(used().isEmpty()).as("it is their turn again").isTrue();
    }

    @Test
    void aWolfAtTheirSideAndNothingElseOfTheBestiary() throws Exception {
        var wolf = Library.idOf(EntryKind.MONSTER, "Lobo").value();
        var aboleth = Library.idOf(EntryKind.MONSTER, "Aboleth").value();
        var companion = UUID.randomUUID();
        var sheetOfTheWolf = campaign + "/catalogue/" + wolf;
        jon.get(sheetOfTheWolf).andExpect(status().isNotFound());
        jon.get(campaign + "/heroes/beasts?text=lobo&upTo=0.25")
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].name").value("Lobo"));

        jon.post(hero(aldric) + "/companions", Map.of("id", companion, "entry", aboleth))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.reason").value("BEAST_NOT_FOUND"));
        jon.post(hero(aldric) + "/companions", Map.of("id", companion, "entry", wolf, "name", "Bruma"))
                .andExpect(status().isNoContent());

        var token = luciaHears.hears("TOKEN").get("token");
        assertThat(token.at("/creature/name").asString()).isEqualTo("Bruma");
        assertThat(token.at("/creature/owner").asString()).isEqualTo(jon.id.toString());
        jon.get(sheetOfTheWolf)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.monster.type").value("BEAST"));
        lucia.get(sheetOfTheWolf).andExpect(status().isNotFound());
        assertThat(whole(jon, aldric).at("/companions/0/id").asString()).isEqualTo(companion.toString());

        // Writing the name of a monster in the sheet does not open its page.
        var curious = Draft.aldric().pickAt("whatever", aboleth.toString()).build();
        jon.put(
                        hero(aldric),
                        Map.of(
                                "name",
                                "Sir Aldric",
                                "emblem",
                                Map.of("drawing", "winged-sword", "enamel", "GOLD"),
                                "build",
                                BuildView.of(curious),
                                "version",
                                0))
                .andExpect(status().isNoContent());
        jon.get(campaign + "/catalogue/" + aboleth).andExpect(status().isNotFound());

        jon.delete(hero(aldric) + "/companions/" + companion).andExpect(status().isNoContent());
        // Whether it is with somebody is something that she can see on the map, and not in his sheet.
        assertThat(luciaHears.hears("HERO").get("hero").has("whole")).isFalse();
        assertThat(luciaHears.hears("TOKEN_GONE").get("token").asString())
                .isEqualTo(token.get("id").asString());
        jon.get(sheetOfTheWolf).andExpect(status().isNotFound());
        assertThat(whole(jon, aldric).get("companions")).isEmpty();
    }

    @Test
    void whoeverGoesWithACharacterOfTheDmStaysToo() throws Exception {
        var witch = UUID.randomUUID();
        var owl = Library.idOf(EntryKind.MONSTER, "Búho").value();
        var companion = UUID.randomUUID();
        write(table.dm(), witch, "Téa", Draft.with(8, 14, 12, 15, 10, 10).build());

        table.dm()
                .post(hero(witch) + "/companions", Map.of("id", companion, "entry", owl, "name", "Ulises"))
                .andExpect(status().isNoContent());

        table.dm()
                .get(campaign + "/characters")
                .andExpect(jsonPath("$.characters[?(@.id == '" + companion + "')].name")
                        .value("Ulises"));
        // Nobody plays with it, so for the others it is one more of the ones that they can meet.
        jon.get(campaign + "/heroes").andExpect(jsonPath("$..companions[*]", hasSize(0)));
    }

    @Test
    void aDruidIsAWolfUntilSomebodyKnocksThemDown() throws Exception {
        var druid = UUID.randomUUID();
        var wolf = Library.idOf(EntryKind.MONSTER, "Lobo").value();
        write(
                jon,
                druid,
                "Bryn",
                Draft.with(10, 12, 14, 10, 16, 10).levels("Druida", 4).build());

        jon.put(hero(druid) + "/form", Map.of("beast", wolf)).andExpect(status().isNoContent());
        var asAWolf = whole(jon, druid);
        assertThat(asAWolf.at("/numbers/armorClass/total").asInt()).isEqualTo(12);
        assertThat(asAWolf.at("/play/form/beast").asString()).isEqualTo(wolf.toString());
        assertThat(asAWolf.at("/play/used/Forma salvaje").asInt()).isEqualTo(1);
        assertThat(healthOf(jon, druid).get("temporary").asInt()).isEqualTo(4);
        // And they bite as it does.
        var bite = asAWolf.at("/numbers/attacks/0");
        assertThat(asAWolf.at("/numbers/attacks")).hasSize(1);
        assertThat(bite.get("name").asString()).isEqualTo("Mordisco");
        assertThat(bite.at("/hit/total").asInt()).isEqualTo(4);
        assertThat(bite.get("dice").asString()).isEqualTo("1d6");
        jon.post(
                        hero(druid) + "/rolls",
                        Map.of(
                                "id",
                                UUID.randomUUID(),
                                "kind",
                                "DAMAGE",
                                "key",
                                bite.get("key").asString(),
                                "edge",
                                "NONE"))
                .andExpect(status().isNoContent());
        lucia.get(campaign + "/characters")
                .andExpect(jsonPath("$.characters[?(@.id == '" + druid + "')].emblem.drawing")
                        .value("wolf-head"));
        jon.get(campaign + "/catalogue/" + wolf).andExpect(status().isOk());

        jon.post(
                        campaign + "/characters/" + druid + "/blows",
                        Map.of("id", UUID.randomUUID(), "kind", "HURT", "amount", 99))
                .andExpect(status().isNoContent());
        assertThat(whole(jon, druid).get("play").has("form")).isFalse();
        lucia.get(campaign + "/characters")
                .andExpect(jsonPath("$.characters[?(@.id == '" + druid + "')].emblem.drawing")
                        .value("winged-sword"));
        jon.put(
                        hero(druid) + "/form",
                        Map.of(
                                "beast",
                                Library.idOf(EntryKind.MONSTER, "Aboleth").value()))
                .andExpect(status().isNotFound());
    }
}
