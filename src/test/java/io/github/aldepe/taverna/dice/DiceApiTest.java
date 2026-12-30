package io.github.aldepe.taverna.dice;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import io.github.aldepe.taverna.Browser;
import io.github.aldepe.taverna.Campaigns;
import io.github.aldepe.taverna.Campaigns.Table;
import io.github.aldepe.taverna.IntegrationTest;
import io.github.aldepe.taverna.People;
import io.github.aldepe.taverna.live.Device;
import io.github.aldepe.taverna.story.Stories;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.web.servlet.ResultActions;

@IntegrationTest
class DiceApiTest {

    @Autowired
    Campaigns campaigns;

    @Autowired
    People people;

    @LocalServerPort
    int port;

    private Table table;
    private String rolls;

    @BeforeEach
    void aCampaign() throws Exception {
        table = campaigns.withAPlayer();
        rolls = "/api/v1/campaigns/" + table.id() + "/rolls";
    }

    private static Map<String, Object> dice(String formula, boolean secret, Integer byHand) {
        var body = new HashMap<String, Object>(Map.of("id", UUID.randomUUID(), "formula", formula, "secret", secret));
        body.put("byHand", byHand);
        return body;
    }

    private ResultActions roll(Browser who, String formula) throws Exception {
        return who.post(rolls, dice(formula, false, null)).andExpect(status().isOk());
    }

    @Test
    void everybodySeesTheDiceWithTheColourOfWhoeverRolls() throws Exception {
        table.player().put("/api/v1/account/dice", Map.of("enamel", "TEAL")).andExpect(status().isNoContent());
        table.player()
                .get("/api/v1/account/dice")
                .andExpect(jsonPath("$.enamel").value("TEAL"));

        try (var dm = Device.of(table.dm(), port).enter(table.id())) {
            String answer = roll(table.player(), "2d6+3")
                    .andExpect(jsonPath("$.name").value("Jon"))
                    .andExpect(jsonPath("$.kind").value("FREE"))
                    .andExpect(jsonPath("$.pieces[0].dice", hasSize(2)))
                    .andExpect(jsonPath("$.pieces[0].bonus").value(3))
                    .andReturn()
                    .getResponse()
                    .getContentAsString();

            var heard = dm.hears("ROLL").get("roll");
            assertThat(heard.get("enamel").asString()).isEqualTo("TEAL");
            assertThat(heard.get("total").asInt()).isEqualTo(JsonPath.<Integer>read(answer, "$.total"));
            var values = heard.at("/pieces/0/dice")
                    .valueStream()
                    .map(die -> die.get("value").asInt())
                    .toList();
            assertThat(values).allSatisfy(value -> assertThat(value).isBetween(1, 6));
            assertThat(values.stream().mapToInt(Integer::intValue).sum() + 3)
                    .isEqualTo(heard.get("total").asInt());
        }
        table.dm().get(rolls).andExpect(jsonPath("$", hasSize(1)));
    }

    @Test
    void theSecretsOfTheDmDoNotLeaveAnyTrace() throws Exception {
        try (var jon = Device.of(table.player(), port).enter(table.id())) {
            table.dm().post(rolls, dice("1d20", true, null)).andExpect(status().isOk());
            roll(table.dm(), "1d4");

            // The next thing that they hear is the one that is not a secret.
            assertThat(jon.hears("ROLL").at("/roll/formulas/0").asString()).isEqualTo("1d4");
            assertThat(jon.everything()).doesNotContain("1d20", "ONLY_DM");
        }
        table.player()
                .get(rolls)
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].formulas", contains("1d4")));
        table.dm().get(rolls).andExpect(jsonPath("$", hasSize(2)));
        table.player()
                .post(rolls, dice("1d20", true, null))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.reason").value("ONLY_THE_DM_HIDES"));
    }

    @Test
    void theSameRollTwiceIsOnlyOne() throws Exception {
        var body = dice("10d10", false, null);
        String first =
                table.player().post(rolls, body).andReturn().getResponse().getContentAsString();
        String again =
                table.player().post(rolls, body).andReturn().getResponse().getContentAsString();

        assertThat(JsonPath.<Integer>read(again, "$.total")).isEqualTo(JsonPath.<Integer>read(first, "$.total"));
        table.player().get(rolls).andExpect(jsonPath("$", hasSize(1)));
        // Somebody else cannot take it.
        table.dm()
                .post(rolls, body)
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.reason").value("ROLL_NOT_VALID"));
    }

    @Test
    void realDiceAreWrittenDown() throws Exception {
        table.player()
                .post(rolls, dice("8d6+1", false, 30))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.byHand").value(true))
                .andExpect(jsonPath("$.total").value(31));
        table.player()
                .post(rolls, dice("8d6", false, 49))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.reason").value("BY_HAND_NOT_VALID"));
    }

    @Test
    void whatIsNotAFormulaIsRefused() throws Exception {
        for (var wrong : List.of("", "7", "hola", "1000d6", "1d20; drop table roll")) {
            table.player()
                    .post(rolls, dice(wrong, false, null))
                    .andExpect(status().isUnprocessableContent())
                    .andExpect(jsonPath("$.reason").value("FORMULA_NOT_VALID"));
        }
        table.player().post(rolls, Map.of("formula", "1d20")).andExpect(status().isBadRequest());
        table.player().get(rolls).andExpect(jsonPath("$", hasSize(0)));
    }

    @Test
    void nobodyFromOutsideHearsTheDice() throws Exception {
        roll(table.player(), "1d20");

        var stranger = people.signedIn("Oier");
        stranger.get(rolls).andExpect(status().isNotFound());
        stranger.post(rolls, dice("1d20", false, null)).andExpect(status().isNotFound());
        people.browser().get(rolls).andExpect(status().isUnauthorized());
        var others = campaigns.withAPlayer();
        others.dm().get("/api/v1/campaigns/" + others.id() + "/rolls").andExpect(jsonPath("$", hasSize(0)));
    }

    @Test
    void theOldestOnesComeByPages() throws Exception {
        for (var i = 0; i < 5; i++) {
            roll(table.player(), "1d6+" + i);
        }
        String page = table.player()
                .get(rolls + "?limit=2")
                .andExpect(jsonPath("$[*].formulas[0]", contains("1d6+4", "1d6+3")))
                .andReturn()
                .getResponse()
                .getContentAsString();
        String last = JsonPath.read(page, "$[1].at");
        table.player()
                .get(rolls + "?limit=2&before=" + last)
                .andExpect(jsonPath("$[*].formulas[0]", contains("1d6+2", "1d6+1")));
    }

    @Test
    void theEveningOnlyCountsWhatEverybodyHasSeen() throws Exception {
        var session = Stories.addPage(table.dm(), table.id(), "SESSION", "La primera noche");
        roll(table.player(), "1d20");
        table.dm()
                .put("/api/v1/campaigns/" + table.id() + "/stage/session", Map.of("session", session))
                .andExpect(status().isNoContent());
        table.player().post(rolls, dice("1d20+5", false, 20)).andExpect(status().isOk());
        table.player().post(rolls, dice("2d20kh1", false, 1)).andExpect(status().isOk());
        table.player().post(rolls, dice("1d20", false, 12)).andExpect(status().isOk());
        roll(table.player(), "3d6");
        table.dm().post(rolls, dice("1d20", true, 20)).andExpect(status().isOk());

        // Without the one that was before the session, the ones of six and the one of the DM.
        table.player()
                .get(rolls + "/evenings/" + session)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].account").value(table.player().id.toString()))
                .andExpect(jsonPath("$[0].rolls").value(3))
                .andExpect(jsonPath("$[0].twenties").value(1))
                .andExpect(jsonPath("$[0].ones").value(1))
                .andExpect(jsonPath("$[0].average").value(11.0));
    }
}
