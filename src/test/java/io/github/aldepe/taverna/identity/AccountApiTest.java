package io.github.aldepe.taverna.identity;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import io.github.aldepe.taverna.Browser;
import io.github.aldepe.taverna.IntegrationTest;
import io.github.aldepe.taverna.Mailbox;
import io.github.aldepe.taverna.People;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpMethod;

@IntegrationTest
class AccountApiTest {

    private static final String NEW_PASSWORD = "cuatro ogros contentos";

    @Autowired
    People people;

    @Autowired
    Mailbox mailbox;

    @ParameterizedTest
    @CsvSource({
        "PUT, /api/v1/account/name",
        "PUT, /api/v1/account/password",
        "POST, /api/v1/account/deletion",
        "GET, /api/v1/account/sessions",
        "DELETE, /api/v1/account/sessions"
    })
    void onlyForWhoIsSignedIn(String method, String path) throws Exception {
        people.browser().send(HttpMethod.valueOf(method), path, Map.of()).andExpect(status().isUnauthorized());
    }

    @Test
    void theNameChangesEverywhere() throws Exception {
        var nerea = people.signedIn("Nerea");

        nerea.put("/api/v1/account/name", Map.of("name", " Nerea la   Bruja "))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Nerea la Bruja"));

        nerea.get("/api/v1/session").andExpect(jsonPath("$.account.name").value("Nerea la Bruja"));
    }

    @Test
    void aNewPasswordClosesTheOtherSessions() throws Exception {
        var here = people.signedIn("Nerea");
        var there = people.browser();
        People.signIn(there, here.email, People.PASSWORD);

        changePassword(here, "wrong")
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.reason").value("WRONG_PASSWORD"));
        changePassword(here, People.PASSWORD).andExpect(status().isNoContent());

        assertIn(here);
        assertOut(there);
        People.signIn(people.browser(), here.email, People.PASSWORD).andExpect(status().isUnauthorized());
        People.signIn(people.browser(), here.email, NEW_PASSWORD).andExpect(status().isOk());
    }

    @Test
    void aStolenSessionCannotBeUsedToGuessThePassword() throws Exception {
        var nerea = people.signedIn("Nerea");
        for (int attempt = 0; attempt < 10; attempt++) {
            nerea.post("/api/v1/account/deletion", Map.of("password", "wrong")).andExpect(status().isForbidden());
        }

        nerea.post("/api/v1/account/deletion", Map.of("password", People.PASSWORD))
                .andExpect(status().isTooManyRequests());
    }

    @Test
    void aForgottenPasswordIsChangedWithTheLinkOfTheMessage() throws Exception {
        var nerea = people.signedIn("Nerea");
        var browser = people.browser();

        browser.post("/api/v1/password-resets", Map.of("email", nerea.email)).andExpect(status().isAccepted());
        var message = mailbox.lastFor(nerea.email);
        assertThat(message.link()).startsWith("http://192.168.1.20:8100/contrasena#");
        reset(browser, message.secret()).andExpect(status().isNoContent());

        assertOut(nerea);
        // The link changes the password and nothing else.
        assertOut(browser);
        People.signIn(browser, nerea.email, NEW_PASSWORD).andExpect(status().isOk());
        reset(browser, message.secret())
                .andExpect(status().isGone())
                .andExpect(jsonPath("$.reason").value("LINK_NOT_VALID"));
    }

    @Test
    void anUnknownAddressGetsTheSameAnswerAndNoMessage() throws Exception {
        var unknown = "nobody-" + UUID.randomUUID() + "@example.com";
        var known = people.account("Nerea").email().value();

        people.browser()
                .post("/api/v1/password-resets", Map.of("email", unknown))
                .andExpect(status().isAccepted());
        people.browser().post("/api/v1/password-resets", Map.of("email", known)).andExpect(status().isAccepted());

        mailbox.lastFor(known);
        assertThat(mailbox.countFor(unknown)).isZero();
    }

    @Test
    void nobodyCanFillTheMailboxOfAnother() throws Exception {
        var email = people.account("Nerea").email().value();
        for (int message = 0; message < 3; message++) {
            people.browser()
                    .post("/api/v1/password-resets", Map.of("email", email))
                    .andExpect(status().isAccepted());
        }

        people.browser()
                .post("/api/v1/password-resets", Map.of("email", email))
                .andExpect(status().isTooManyRequests());
        mailbox.waitFor(email, 3);
        assertThat(mailbox.countFor(email)).isEqualTo(3);
    }

    @Test
    void aDeletedAccountIsGoneForGood() throws Exception {
        var here = people.signedIn("Nerea");
        var there = people.browser();
        People.signIn(there, here.email, People.PASSWORD);

        here.post("/api/v1/account/deletion", Map.of("password", People.PASSWORD))
                .andExpect(status().isNoContent());

        assertOut(here);
        assertOut(there);
        People.signIn(people.browser(), here.email, People.PASSWORD).andExpect(status().isUnauthorized());
    }

    private static org.springframework.test.web.servlet.ResultActions changePassword(Browser browser, String current)
            throws Exception {
        return browser.put("/api/v1/account/password", Map.of("currentPassword", current, "newPassword", NEW_PASSWORD));
    }

    private static org.springframework.test.web.servlet.ResultActions reset(Browser browser, String secret)
            throws Exception {
        return browser.post("/api/v1/password-resets/completion", Map.of("secret", secret, "password", NEW_PASSWORD));
    }

    private static void assertIn(Browser browser) throws Exception {
        browser.get("/api/v1/account/sessions").andExpect(status().isOk());
    }

    private static void assertOut(Browser browser) throws Exception {
        browser.get("/api/v1/account/sessions").andExpect(status().isUnauthorized());
        browser.get("/api/v1/session").andExpect(jsonPath("$.account").doesNotExist());
    }
}
