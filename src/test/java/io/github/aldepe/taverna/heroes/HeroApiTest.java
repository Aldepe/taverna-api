package io.github.aldepe.taverna.heroes;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import io.github.aldepe.taverna.Browser;
import io.github.aldepe.taverna.Campaigns;
import io.github.aldepe.taverna.Campaigns.Table;
import io.github.aldepe.taverna.IntegrationTest;
import io.github.aldepe.taverna.People;
import io.github.aldepe.taverna.People.Person;
import io.github.aldepe.taverna.catalogue.application.Library;
import io.github.aldepe.taverna.catalogue.domain.EntryKind;
import io.github.aldepe.taverna.heroes.domain.Build;
import io.github.aldepe.taverna.heroes.domain.Draft;
import io.github.aldepe.taverna.heroes.infrastructure.view.BuildView;
import io.github.aldepe.taverna.images.Pictures;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpMethod;
import org.springframework.test.web.servlet.ResultActions;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

@IntegrationTest
class HeroApiTest {

    private static final JsonMapper JSON = JsonMapper.shared();

    @Autowired
    Campaigns campaigns;

    @Autowired
    People people;

    private Table table;
    private Person jon;
    private Person lucia;
    private String campaign;
    private UUID aldric;

    @BeforeEach
    void aldricIsAPaladinOfLevelFive() throws Exception {
        table = campaigns.withAPlayer();
        jon = table.player();
        lucia = campaigns.join(table.id(), "Lucía");
        campaign = "/api/v1/campaigns/" + table.id();
        aldric = UUID.randomUUID();
        grant(5);
        write(jon, aldric, "Sir Aldric", Draft.aldric().build(), 0).andExpect(status().isNoContent());
    }

    private void grant(int level) throws Exception {
        table.dm().put(campaign + "/heroes/level", Map.of("level", level)).andExpect(status().isNoContent());
    }

    private String hero(UUID id) {
        return campaign + "/heroes/" + id;
    }

    private static Map<String, Object> sheet(String name, Build build, int version) {
        return new HashMap<>(Map.of(
                "name",
                name,
                "emblem",
                Map.of("drawing", "winged-sword", "enamel", "GOLD"),
                "build",
                BuildView.of(build),
                "version",
                version));
    }

    private ResultActions write(Browser who, UUID id, String name, Build build, int version) throws Exception {
        return who.put(hero(id), sheet(name, build, version));
    }

    private ResultActions play(Browser who, UUID id, Map<String, Object> changes) throws Exception {
        return who.send(HttpMethod.PATCH, hero(id) + "/play", changes);
    }

    private ResultActions look(Browser who, UUID id) throws Exception {
        return who.get(hero(id)).andExpect(status().isOk());
    }

    private <T> T character(Browser who, UUID id, String what) throws Exception {
        String all = who.get(campaign + "/characters")
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();
        List<T> found = JsonPath.read(all, "$.characters[?(@.id == '" + id + "')]." + what);
        return found.isEmpty() ? null : found.getFirst();
    }

    @Test
    void whatIsChosenComesBackWorkedOut() throws Exception {
        look(jon, aldric)
                .andExpect(jsonPath("$.level").value(5))
                .andExpect(jsonPath("$.classes[0].name").value("Paladín"))
                .andExpect(jsonPath("$.whole.version").value(0))
                .andExpect(jsonPath("$.whole.granted").value(5))
                .andExpect(jsonPath("$.whole.numbers.armorClass.total").value(19.0))
                .andExpect(jsonPath("$.whole.numbers.armorClass.shares[*].name")
                        .value(contains("Cota de malla", "Escudo", "Defensa")))
                .andExpect(jsonPath("$.whole.numbers.hitPoints.total").value(44.0))
                .andExpect(jsonPath("$.whole.numbers.attacks[0].name").value("Espada larga"))
                .andExpect(jsonPath("$.whole.numbers.attacks[0].hit.total").value(7.0))
                .andExpect(jsonPath("$.whole.numbers.slots", contains(4, 2)))
                .andExpect(
                        jsonPath("$.whole.numbers.casters[0].difficulty.total").value(13.0))
                .andExpect(jsonPath("$.whole.build.levels", hasSize(5)))
                .andExpect(jsonPath("$.whole.build.scores.STRENGTH").value(15))
                .andExpect(jsonPath("$.whole.play.inspired").value(false));

        // The same creature is on the table, with these numbers.
        assertThat(this.<String>character(jon, aldric, "name")).isEqualTo("Sir Aldric");
        assertThat(this.<Integer>character(jon, aldric, "health.max")).isEqualTo(44);
        assertThat(this.<Integer>character(jon, aldric, "sheet.armorClass")).isEqualTo(19);
        assertThat(this.<String>character(jon, aldric, "sheet.speed")).isEqualTo("9 m");
        assertThat(this.<Boolean>character(jon, aldric, "hasSheet")).isTrue();
    }

    @Test
    void theirCompanionsOnlyKnowTheirClassAndTheirLevel() throws Exception {
        look(lucia, aldric)
                .andExpect(jsonPath("$.classes[0].name").value("Paladín"))
                .andExpect(jsonPath("$.whole").doesNotExist());
        lucia.get(campaign + "/heroes")
                .andExpect(jsonPath("$.level").value(5))
                .andExpect(jsonPath("$.heroes", hasSize(1)))
                .andExpect(jsonPath("$.heroes[0].whole").doesNotExist());
        table.dm()
                .get(campaign + "/heroes")
                .andExpect(jsonPath("$.heroes[0].whole.numbers.passivePerception.total")
                        .value(11.0));
        assertThat(this.<Object>character(lucia, aldric, "sheet")).isNull();

        var stranger = people.signedIn("Oier");
        stranger.get(campaign + "/heroes").andExpect(status().isNotFound());
        stranger.get(hero(aldric)).andExpect(status().isNotFound());
        people.browser().get(hero(aldric)).andExpect(status().isUnauthorized());
        // The same identifier from another campaign is nothing.
        var other = campaigns.withAPlayer();
        other.dm().get("/api/v1/campaigns/" + other.id() + "/heroes/" + aldric).andExpect(status().isNotFound());
        other.dm()
                .put("/api/v1/campaigns/" + other.id() + "/heroes/" + aldric, sheet("Mío", Build.EMPTY, 0))
                .andExpect(status().is4xxClientError());
        assertThat(this.<String>character(jon, aldric, "name")).isEqualTo("Sir Aldric");
    }

    @Test
    void nobodyTouchesTheCharacterOfSomebodyElse() throws Exception {
        var roll = Map.of("id", UUID.randomUUID(), "kind", "SKILL", "key", "STEALTH", "edge", "NONE");
        var beast = Library.idOf(EntryKind.MONSTER, "Lobo").value();
        var attempts = List.of(
                write(lucia, aldric, "Mío", Build.EMPTY, 0),
                play(lucia, aldric, Map.of("inspired", true)),
                lucia.post(hero(aldric) + "/rests", Map.of("kind", "LONG")),
                lucia.post(hero(aldric) + "/rolls", roll),
                lucia.post(
                        hero(aldric) + "/casts",
                        Map.of("id", UUID.randomUUID(), "spell", "x", "payment", "NOTHING", "edge", "NONE")),
                lucia.put(hero(aldric) + "/form", Map.of("beast", beast)),
                lucia.delete(hero(aldric) + "/form"),
                lucia.post(hero(aldric) + "/companions", Map.of("id", UUID.randomUUID(), "entry", beast)),
                lucia.upload(hero(aldric) + "/portrait", Map.of("image", Pictures.webp()), Map.of()),
                lucia.delete(hero(aldric) + "/portrait"),
                lucia.delete(hero(aldric)));
        for (var attempt : attempts) {
            attempt.andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.reason").value("HERO_NOT_FOUND"));
        }
        // And what is for the DM is for the DM.
        for (var player : List.of(jon, lucia)) {
            player.put(campaign + "/heroes/level", Map.of("level", 20)).andExpect(status().isForbidden());
            player.put(hero(aldric) + "/level", Map.of("level", 20)).andExpect(status().isForbidden());
            player.post(hero(aldric) + "/gifts", Map.of("things", List.of(), "purse", purse(100)))
                    .andExpect(status().isForbidden());
            player.post(campaign + "/roll-requests", request("SKILL", "STEALTH", false, List.of(aldric)))
                    .andExpect(status().isForbidden());
        }
        look(jon, aldric).andExpect(jsonPath("$.whole.play.inspired").value(false));
    }

    private static Map<String, Object> purse(int gold) {
        return Map.of("copper", 0, "silver", 0, "electrum", 0, "gold", gold, "platinum", 0);
    }

    private static Map<String, Object> request(String kind, String key, boolean blind, List<UUID> characters) {
        return Map.of(
                "id",
                UUID.randomUUID(),
                "kind",
                kind,
                "key",
                key,
                "difficulty",
                15,
                "blind",
                blind,
                "characters",
                characters,
                "tokens",
                List.of());
    }

    @Test
    void aLevelIsOnlyTakenWhenTheDmSaysSo() throws Exception {
        var ofSix = Draft.aldric().levels("Paladín", 1).build();

        write(jon, aldric, "Sir Aldric", ofSix, 0)
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.reason").value("LEVEL_NOT_GRANTED"));
        grant(6);
        look(jon, aldric)
                .andExpect(jsonPath("$.whole.granted").value(6))
                .andExpect(jsonPath("$.level").value(5));
        write(jon, aldric, "Sir Aldric", ofSix, 0).andExpect(status().isNoContent());
        look(jon, aldric).andExpect(jsonPath("$.level").value(6));
        // They win what the level gives, and only one of them can go on alone.
        assertThat(this.<Integer>character(jon, aldric, "health.current")).isEqualTo(52);
        table.dm().put(hero(aldric) + "/level", Map.of("level", 8)).andExpect(status().isNoContent());
        grant(7);
        look(jon, aldric).andExpect(jsonPath("$.whole.granted").value(8));
        table.dm().put(hero(aldric) + "/level", Map.of("level", 21)).andExpect(status().isUnprocessableContent());

        // The DM can take it back, and what had been chosen is still there.
        table.dm().put(hero(aldric) + "/level", Map.of("level", 3)).andExpect(status().isNoContent());
        look(jon, aldric)
                .andExpect(jsonPath("$.level").value(3))
                .andExpect(jsonPath("$.whole.build.levels", hasSize(6)));
    }

    @Test
    void nobodyUndoesWhatTheyHaveNotSeen() throws Exception {
        write(jon, aldric, "Aldric el Bravo", Draft.aldric().gold(10).build(), 0)
                .andExpect(status().isNoContent());

        write(table.dm(), aldric, "Otro", Draft.aldric().build(), 0)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.reason").value("HERO_CHANGED"));
        look(jon, aldric)
                .andExpect(jsonPath("$.whole.version").value(1))
                .andExpect(jsonPath("$.whole.build.purse.gold").value(10));
        assertThat(this.<String>character(lucia, aldric, "name")).isEqualTo("Aldric el Bravo");
    }

    @Test
    void whatDoesNotMakeSenseIsRefused() throws Exception {
        var wrong = sheet("Sir Aldric", Draft.aldric().build(), 0);
        wrong.put("emblem", Map.of("drawing", "../../etc/passwd", "enamel", "GOLD"));
        jon.put(hero(aldric), wrong).andExpect(status().isBadRequest());
        write(jon, aldric, "x".repeat(100), Draft.aldric().build(), 0).andExpect(status().isUnprocessableContent());
        write(jon, aldric, " ", Draft.aldric().build(), 0).andExpect(status().isUnprocessableContent());
        for (var impossible : List.<Map<String, Object>>of(
                Map.of("scores", Map.of("STRENGTH", 99)),
                Map.of("purse", purse(-1)),
                Map.of("picks", Map.of("x", List.of("y".repeat(121)))),
                Map.of("levels", Collections.nCopies(21, Map.of("class", UUID.randomUUID()))))) {
            var build = JSON.convertValue(
                    BuildView.of(Draft.aldric().build()), new TypeReference<HashMap<String, Object>>() {});
            build.putAll(impossible);
            var sheet = sheet("Sir Aldric", Build.EMPTY, 0);
            sheet.put("build", build);
            jon.put(hero(aldric), sheet).andExpect(status().is4xxClientError());
        }
        jon.put(hero(aldric), Map.of("name", "Sir Aldric")).andExpect(status().isBadRequest());
        look(jon, aldric).andExpect(jsonPath("$.whole.version").value(0));
    }

    @Test
    void aSheetCanBeTriedOutWithoutSavingIt() throws Exception {
        jon.post(
                        campaign + "/heroes/reckonings",
                        BuildView.of(Draft.with(15, 14, 13, 12, 10, 8)
                                .levels("Mago", 1)
                                .build()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.hitPoints.total").value(7.0))
                .andExpect(jsonPath("$.decisions[?(@.of == 'SPELL')].amount", contains(3, 6, 4)))
                .andExpect(jsonPath("$.slots", contains(2)));
        jon.get(campaign + "/heroes").andExpect(jsonPath("$.heroes", hasSize(1)));
        people.signedIn("Oier")
                .post(campaign + "/heroes/reckonings", BuildView.of(Build.EMPTY))
                .andExpect(status().isNotFound());
    }

    @Test
    void whatIsSpentIsWrittenDownAndComesBackWithARest() throws Exception {
        play(
                        jon,
                        aldric,
                        Map.of(
                                "used", Map.of("Canalizar divinidad", 2, "Imponer las manos", 12, "Inventado", 5),
                                "slots", Map.of("1", 3, "2", 9),
                                "hitDice", Map.of("10", 2),
                                "inspired", true,
                                "concentration", Map.of("name", "Bendición")))
                .andExpect(status().isNoContent());
        look(jon, aldric)
                .andExpect(jsonPath("$.whole.play.used['Canalizar divinidad']").value(2))
                .andExpect(jsonPath("$.whole.play.used['Inventado']").doesNotExist())
                .andExpect(jsonPath("$.whole.play.slots['1']").value(3))
                .andExpect(jsonPath("$.whole.play.slots['2']").value(2))
                .andExpect(jsonPath("$.whole.play.concentration.name").value("Bendición"))
                // What has been chosen has not changed.
                .andExpect(jsonPath("$.whole.version").value(0));

        jon.post(hero(aldric) + "/rests", Map.of("kind", "SHORT")).andExpect(status().isNoContent());
        look(jon, aldric)
                .andExpect(jsonPath("$.whole.play.used['Canalizar divinidad']").value(1))
                .andExpect(jsonPath("$.whole.play.used['Imponer las manos']").value(12))
                .andExpect(jsonPath("$.whole.play.slots['1']").value(3));

        play(jon, aldric, Map.of("inspired", false)).andExpect(status().isNoContent());
        jon.post(
                        campaign + "/characters/" + aldric + "/blows",
                        Map.of("id", UUID.randomUUID(), "kind", "HURT", "amount", 30))
                .andExpect(status().isNoContent());
        jon.put(campaign + "/characters/" + aldric + "/states/EXHAUSTION", Map.of("level", 1))
                .andExpect(status().isNoContent());
        look(jon, aldric).andExpect(jsonPath("$.whole.numbers.speed.total").value(7.5));

        jon.post(hero(aldric) + "/rests", Map.of("kind", "LONG")).andExpect(status().isNoContent());
        look(jon, aldric)
                .andExpect(jsonPath("$.whole.play.used").isEmpty())
                .andExpect(jsonPath("$.whole.play.slots").isEmpty())
                .andExpect(jsonPath("$.whole.play.hitDice").isEmpty())
                .andExpect(jsonPath("$.whole.play.concentration").doesNotExist())
                // It is one of the things of being human.
                .andExpect(jsonPath("$.whole.play.inspired").value(true))
                .andExpect(jsonPath("$.whole.numbers.speed.total").value(9.0));
        assertThat(this.<Integer>character(jon, aldric, "health.current")).isEqualTo(44);
        assertThat(this.<List<?>>character(jon, aldric, "states")).isEmpty();
        assertThat(this.<String>character(jon, aldric, "sheet.speed")).isEqualTo("9 m");
    }

    @Test
    void somebodyWhoWasOnTheTableCanGetASheet() throws Exception {
        // As the ones of the campaigns that there were before the sheets.
        var old = UUID.randomUUID();
        write(
                        table.dm(),
                        old,
                        "Lía",
                        Draft.with(8, 14, 12, 16, 10, 10).levels("Mago", 1).build(),
                        0)
                .andExpect(status().isNoContent());
        look(table.dm(), old).andExpect(jsonPath("$.whole.granted").value(5));
        assertThat(this.<String>character(lucia, old, "name")).isEqualTo("Lía");
        // Only the DM plays with it, until they give it to somebody.
        write(lucia, old, "Mía", Build.EMPTY, 0).andExpect(status().isNotFound());
        var given =
                sheet("Lía", Draft.with(8, 14, 12, 16, 10, 10).levels("Mago", 1).build(), 0);
        given.put("owner", lucia.id.value());
        table.dm().put(hero(old), given).andExpect(status().isNoContent());
        look(lucia, old).andExpect(jsonPath("$.whole.version").value(1));
        // And a player cannot give theirs to anybody.
        var stolen =
                sheet("Lía", Draft.with(8, 14, 12, 16, 10, 10).levels("Mago", 1).build(), 1);
        stolen.put("owner", jon.id.value());
        lucia.put(hero(old), stolen).andExpect(status().isNoContent());
        look(lucia, old).andExpect(jsonPath("$.whole").exists());
        look(jon, old).andExpect(jsonPath("$.whole").doesNotExist());
    }

    @Test
    void aPortraitIsForAllTheCompanions() throws Exception {
        String image = JsonPath.read(
                jon.upload(hero(aldric) + "/portrait", Map.of("image", Pictures.webp()), Map.of())
                        .andExpect(status().isCreated())
                        .andReturn()
                        .getResponse()
                        .getContentAsString(),
                "$.id");

        assertThat(this.<String>character(lucia, aldric, "image")).isEqualTo(image);
        lucia.get("/api/v1/images/" + image).andExpect(status().isOk());
        people.signedIn("Oier").get("/api/v1/images/" + image).andExpect(status().isNotFound());
        jon.upload(hero(aldric) + "/portrait", Map.of("image", "not an image".getBytes()), Map.of())
                .andExpect(status().is4xxClientError());

        jon.delete(hero(aldric) + "/portrait").andExpect(status().isNoContent());
        assertThat(this.<String>character(lucia, aldric, "image")).isNull();
        lucia.get("/api/v1/images/" + image).andExpect(status().isNotFound());
    }

    @Test
    void eachPlayerDeletesTheirs() throws Exception {
        jon.delete(hero(aldric)).andExpect(status().isNoContent());

        jon.get(hero(aldric)).andExpect(status().isNotFound());
        assertThat(this.<String>character(table.dm(), aldric, "name")).isNull();
    }

    @Test
    void whatTheDmWritesForThemCannotBeDeletedWhileTheyUseIt() throws Exception {
        var oath = UUID.randomUUID();
        var paladin = Library.idOf(EntryKind.CLASS, "Paladín").value();
        var trait = Map.of("key", "luz", "name", "Luz del faro", "level", 3, "text", "Das luz.");
        var entry = Map.of(
                "id",
                oath,
                "name",
                "Juramento del faro",
                "sheet",
                Map.of(
                        "subclass",
                        Map.of("class", paladin, "text", "Los que guardan la costa.", "features", List.of(trait))));
        table.dm().post(campaign + "/entries", entry).andExpect(status().isNoContent());
        jon.post(campaign + "/entries", entry).andExpect(status().isForbidden());

        // The players of the campaign can choose it like any other.
        jon.get(campaign + "/catalogue?kinds=SUBCLASS&categories=" + paladin)
                .andExpect(jsonPath("$[*].name", hasItem("Juramento del faro")));
        var build = Draft.aldric()
                .pick(EntryKind.CLASS, "Paladín", "subclass", oath.toString())
                .build();
        write(jon, aldric, "Sir Aldric", build, 0).andExpect(status().isNoContent());
        look(jon, aldric)
                .andExpect(jsonPath("$.classes[0].subclass").value("Juramento del faro"))
                .andExpect(jsonPath("$.whole.numbers.features[*].name", hasItem("Luz del faro")));

        table.dm()
                .delete(campaign + "/entries/" + oath)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.reason").value("ENTRY_IN_USE"));
        // In the campaign of somebody else it does not exist, not even for who already knows its identifier.
        var other = campaigns.withAPlayer();
        var there = "/api/v1/campaigns/" + other.id();
        other.player()
                .put(
                        there + "/heroes/" + UUID.randomUUID(),
                        sheet(
                                "Copia",
                                Draft.aldric()
                                        .pick(EntryKind.CLASS, "Paladín", "subclass", oath.toString())
                                        .build(),
                                0))
                .andExpect(status().isForbidden());
        other.player()
                .post(there + "/heroes/reckonings", BuildView.of(build))
                .andExpect(jsonPath("$.features[*].name", not(hasItem("Luz del faro"))));
    }
}
