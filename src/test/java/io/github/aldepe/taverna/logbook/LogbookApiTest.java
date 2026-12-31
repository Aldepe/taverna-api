package io.github.aldepe.taverna.logbook;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.startsWith;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import io.github.aldepe.taverna.Campaigns;
import io.github.aldepe.taverna.IntegrationTest;
import io.github.aldepe.taverna.People;
import io.github.aldepe.taverna.People.Person;
import io.github.aldepe.taverna.live.Device;
import io.github.aldepe.taverna.story.Stories;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.web.servlet.ResultActions;

@IntegrationTest
class LogbookApiTest {

    private static final String LOGBOOK = "/api/v1/logbook";

    @Autowired
    People people;

    @Autowired
    Campaigns campaigns;

    @Autowired
    JdbcClient database;

    @LocalServerPort
    int port;

    private Person keeper;

    @BeforeEach
    void anEmptyLog() throws Exception {
        keeper = people.keeper("Vera");
        database.sql("delete from logbook").update();
    }

    /** What has happened and to whom, the newest first. */
    private List<String> written() throws Exception {
        List<Map<String, Object>> lines =
                JsonPath.read(textOf(keeper.get(LOGBOOK).andExpect(status().isOk())), "$.lines");
        return lines.stream()
                .map(line -> line.get("what") + " " + line.get("who")
                        + (line.get("about") == null ? "" : ": " + line.get("about")))
                .toList();
    }

    private static String textOf(ResultActions answer) throws Exception {
        return answer.andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
    }

    @Test
    void itSaysWhoSignsInAndFromWhere() throws Exception {
        var jon = people.account("Jon");
        People.signIn(people.browser(), jon.email().toString(), "no es esta").andExpect(status().isUnauthorized());
        People.signIn(people.browser(), "nobody@example.com", "no es esta").andExpect(status().isUnauthorized());
        People.signIn(people.browser(), jon.email().toString(), People.PASSWORD).andExpect(status().isOk());

        assertThat(written()).containsExactly("SIGNED_IN Jon", "WRONG_PASSWORD ", "WRONG_PASSWORD Jon");
        keeper.get(LOGBOOK)
                .andExpect(jsonPath("$.lines[0].fromOutside").value(false))
                .andExpect(jsonPath("$.lines[0].browser").value(startsWith("Browser of")))
                .andExpect(jsonPath("$.more").value(false));
    }

    @Test
    void whatIsRepeatedIsOnlyOneLine() throws Exception {
        var jon = people.account("Jon");
        var browser = people.browser();
        for (var i = 0; i < 4; i++) {
            People.signIn(browser, jon.email().toString(), "no es esta").andExpect(status().isUnauthorized());
        }

        assertThat(written()).containsExactly("WRONG_PASSWORD Jon");
        keeper.get(LOGBOOK).andExpect(jsonPath("$.lines[0].times").value(4));
    }

    @Test
    void openingACampaignIsComingIn() throws Exception {
        var table = campaigns.withAPlayer();
        database.sql("delete from logbook").update();

        for (var i = 0; i < 2; i++) {
            try (var player = Device.of(table.player(), port).enter(table.id())) {
                assertThat(player).isNotNull();
            }
        }

        assertThat(written()).containsExactly("CAME_IN Jon");
        keeper.get(LOGBOOK).andExpect(jsonPath("$.lines[0].times").value(2));
    }

    @Test
    void itSaysWhoComesAndWhoGoes() throws Exception {
        var table = campaigns.withAPlayer();
        String link = JsonPath.read(
                textOf(table.dm()
                        .post("/api/v1/campaigns/" + table.id() + "/invitation", Map.of("days", 7, "people", 5))),
                "$.link");
        people.signedIn("Lucía")
                .post("/api/v1/invitations/acceptance", Map.of("invitation", link.split("#")[1]))
                .andExpect(status().is2xxSuccessful());
        assertThat(written()).startsWith("JOINED Lucía");
        table.player().delete("/api/v1/campaigns/" + table.id() + "/membership").andExpect(status().isNoContent());
        assertThat(written()).startsWith("LEFT Jon");

        var another = campaigns.withAPlayer();
        another.dm()
                .delete("/api/v1/campaigns/" + another.id() + "/players/" + another.player().id)
                .andExpect(status().isNoContent());
        assertThat(written()).startsWith("TAKEN_OUT Nerea: Jon");
        keeper.get(LOGBOOK).andExpect(jsonPath("$.lines[0].campaign").value("La sombra del faro"));
    }

    /** Whoever has Taverna in their PC can be a player, and the name of a page can say how the story ends. */
    @Test
    void whatIsDeletedOnlyHasANameForItsDm() throws Exception {
        var table = campaigns.withAPlayer();
        var page = Stories.addPage(table.dm(), table.id(), "SCENE", "El faro se hunde");
        table.dm().delete("/api/v1/campaigns/" + table.id() + "/pages/" + page).andExpect(status().isNoContent());
        assertThat(written()).startsWith("THROWN_AWAY Nerea");
        keeper.get(LOGBOOK)
                .andExpect(jsonPath("$.lines[0].kind").value("PAGE"))
                .andExpect(jsonPath("$.lines[0].campaign").value("La sombra del faro"))
                .andExpect(jsonPath("$.lines[*].about", not(hasItem("El faro se hunde"))));

        table.dm().post("/api/v1/trash/" + page + "/return", Map.of()).andExpect(status().isNoContent());
        table.dm().delete("/api/v1/campaigns/" + table.id() + "/pages/" + page).andExpect(status().isNoContent());
        table.dm().delete("/api/v1/trash/" + page).andExpect(status().isNoContent());
        table.dm().delete("/api/v1/campaigns/" + table.id()).andExpect(status().isNoContent());
        assertThat(written())
                .startsWith(
                        "THROWN_AWAY Nerea: La sombra del faro",
                        "DELETED_FOR_GOOD Nerea",
                        "THROWN_AWAY Nerea",
                        "BROUGHT_BACK Nerea");

        var own = campaigns.create(keeper, "La mía");
        var secret = Stories.addPage(keeper, own, "SCENE", "La trampa");
        keeper.delete("/api/v1/campaigns/" + own + "/pages/" + secret).andExpect(status().isNoContent());
        assertThat(written()).startsWith("THROWN_AWAY Vera: La trampa");
    }

    @Test
    void itSaysWhatHappensWithThePasswordsAndTheAccounts() throws Exception {
        var jon = people.signedIn("Jon");
        jon.put(
                        "/api/v1/account/password",
                        Map.of("currentPassword", People.PASSWORD, "newPassword", "otra frase muy larga de verdad"))
                .andExpect(status().isNoContent());
        jon.post("/api/v1/account/deletion", Map.of("password", "otra frase muy larga de verdad"))
                .andExpect(status().isNoContent());

        assertThat(written()).startsWith("ACCOUNT_DELETED Jon", "PASSWORD_CHANGED Jon");
    }

    @Test
    void itComesInPieces() throws Exception {
        database.sql("""
                        insert into logbook (what, account_name, campaign_name, about, from_outside, browser, happened_at, last_at, times)
                        select 'SIGNED_IN', 'Persona ' || n, '', '', true, '', now(), now(), 1 from generate_series(1, 50) n
                        """).update();

        var first = keeper.get(LOGBOOK)
                .andExpect(jsonPath("$.lines", hasSize(40)))
                .andExpect(jsonPath("$.more").value(true))
                .andExpect(jsonPath("$.lines[0].who").value("Persona 50"));
        int last = JsonPath.read(textOf(first), "$.lines[39].id");

        keeper.get(LOGBOOK + "?before=" + last)
                .andExpect(jsonPath("$.lines", hasSize(10)))
                .andExpect(jsonPath("$.more").value(false))
                .andExpect(jsonPath("$.lines[9].who").value("Persona 1"));
    }

    @Test
    void afterHalfAYearItIsForgotten() throws Exception {
        database.sql("""
                        insert into logbook (what, account_name, campaign_name, about, from_outside, browser, happened_at, last_at, times)
                        values ('SIGNED_IN', 'Hace mucho', '', '', true, '', now() - interval '181 days', now() - interval '181 days', 1)
                        """).update();

        people.signedIn("Jon");

        assertThat(written()).doesNotContain("SIGNED_IN Hace mucho");
    }

    @Test
    void itIsOnlyForWhoeverLooksAfterTaverna() throws Exception {
        people.signedIn("Jon").get(LOGBOOK).andExpect(status().isForbidden());
        people.browser().get(LOGBOOK).andExpect(status().isUnauthorized());
    }
}
