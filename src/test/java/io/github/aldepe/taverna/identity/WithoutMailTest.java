package io.github.aldepe.taverna.identity;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import io.github.aldepe.taverna.Browser;
import io.github.aldepe.taverna.IntegrationTest;
import io.github.aldepe.taverna.People;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.TestPropertySource;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** A Taverna that does not send messages. What would have been in them is given to whoever asks for it. */
@IntegrationTest
@TestPropertySource(properties = "taverna.mail-from=")
class WithoutMailTest {

    private static final String PASSWORD = "tres tristes trasgos";

    @Autowired
    People people;

    @BeforeEach
    void aNewTaverna() {
        people.forgetEveryone();
    }

    private static String anAddress() {
        return "somebody-" + UUID.randomUUID() + "@example.com";
    }

    private static JsonNode read(String json) {
        return JsonMapper.shared().readTree(json);
    }

    private static String secretFor(Browser browser, Map<String, String> request) throws Exception {
        var answer = browser.post("/api/v1/sign-ups", request)
                .andExpect(status().isAccepted())
                .andReturn();
        return read(answer.getResponse().getContentAsString()).get("secret").asString();
    }

    private static Browser signedUp(Browser browser, String email, String invitation, String name) throws Exception {
        var secret = secretFor(browser, Map.of("email", email, "invitation", invitation));
        browser.post(
                        "/api/v1/accounts",
                        Map.of("secret", secret, "invitation", invitation, "name", name, "password", PASSWORD))
                .andExpect(status().isCreated());
        return browser;
    }

    @Test
    void whoeverHasAnInvitationGetsInAtOnce() throws Exception {
        var dm = people.browser();
        dm.get("/api/v1/session")
                .andExpect(jsonPath("$.sendsMail").value(false))
                .andExpect(jsonPath("$.firstAccount").value(true));
        signedUp(dm, anAddress(), "", "Nerea");
        var campaign = read(dm.post("/api/v1/campaigns", Map.of("name", "La sombra del faro", "description", ""))
                        .andReturn()
                        .getResponse()
                        .getContentAsString())
                .get("id")
                .asString();
        var link = read(dm.post("/api/v1/campaigns/" + campaign + "/invitation", Map.of("days", 1, "people", 1))
                        .andReturn()
                        .getResponse()
                        .getContentAsString())
                .get("link")
                .asString();
        var invitation = link.substring(link.indexOf('#') + 1);

        var player = signedUp(new Browser(people.mvc(), "203.0.113.20"), anAddress(), invitation, "Jon");
        player.post("/api/v1/invitations/acceptance", Map.of("invitation", invitation))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.campaign").value(campaign));
    }

    @Test
    void nobodyElseDoes() throws Exception {
        people.account("Nerea");

        people.browser()
                .post("/api/v1/sign-ups", Map.of("email", anAddress()))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.reason").value("INVITATION_NEEDED"));
    }

    @Test
    void thereIsNoMessageToRecoverAPassword() throws Exception {
        var email = people.account("Nerea").email().value();

        people.browser()
                .post("/api/v1/password-resets", Map.of("email", email))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.reason").value("WITHOUT_MAIL"));
        assertThat(email).isNotEmpty();
    }
}
