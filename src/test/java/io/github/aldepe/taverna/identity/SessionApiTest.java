package io.github.aldepe.taverna.identity;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import io.github.aldepe.taverna.Browser;
import io.github.aldepe.taverna.IntegrationTest;
import io.github.aldepe.taverna.People;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;

@IntegrationTest
class SessionApiTest {

    private static final String SESSIONS = "/api/v1/account/sessions";

    @Autowired
    People people;

    @Autowired
    JdbcClient database;

    @Test
    void whoSignsOutHasToSignInAgain() throws Exception {
        var nerea = people.signedIn("Nerea");
        nerea.get(SESSIONS).andExpect(status().isOk());

        nerea.delete("/api/v1/session").andExpect(status().isNoContent());

        nerea.get(SESSIONS).andExpect(status().isUnauthorized());
        nerea.delete("/api/v1/session").andExpect(status().isNoContent());
    }

    @Test
    void aWrongPasswordAndAnUnknownAddressGetTheSameAnswer() throws Exception {
        var account = people.account("Nerea");

        var wrongPassword = People.signIn(people.browser(), account.email().value(), "wrong");
        var unknownAddress = People.signIn(people.browser(), "nobody@example.com", People.PASSWORD);

        wrongPassword.andExpect(status().isUnauthorized());
        assertThat(wrongPassword.andReturn().getResponse().getContentAsString())
                .isEqualTo(unknownAddress.andReturn().getResponse().getContentAsString())
                .contains("WRONG_CREDENTIALS");
    }

    @Test
    void afterTenFailuresEvenTheRightPasswordHasToWait() throws Exception {
        var account = people.account("Nerea");
        var email = account.email().value();
        var attacker = people.browser();
        for (int attempt = 0; attempt < 10; attempt++) {
            People.signIn(attacker, email, "wrong").andExpect(status().isUnauthorized());
        }

        People.signIn(attacker, email, People.PASSWORD)
                .andExpect(status().isTooManyRequests())
                .andExpect(header().string("Retry-After", "900"));
        // The owner, in another device, is not shut out.
        People.signIn(people.browser(), email, People.PASSWORD).andExpect(status().isOk());
    }

    @Test
    void thePlacesWhereTheAccountIsOpenCanBeSeenAndClosed() throws Exception {
        var phone = people.signedIn("Nerea");
        var laptop = anotherDeviceOf(phone);
        var tablet = anotherDeviceOf(phone);

        phone.get(SESSIONS).andExpect(jsonPath("$", hasSize(3)));
        List<String> laptopSession = JsonPath.read(
                laptop.get(SESSIONS).andReturn().getResponse().getContentAsString(), "$[?(@.current == true)].id");
        phone.delete(SESSIONS + "/" + laptopSession.getFirst()).andExpect(status().isNoContent());

        laptop.get(SESSIONS).andExpect(status().isUnauthorized());
        tablet.get(SESSIONS).andExpect(status().isOk());

        phone.delete(SESSIONS).andExpect(status().isNoContent());

        tablet.get(SESSIONS).andExpect(status().isUnauthorized());
        phone.get(SESSIONS).andExpect(jsonPath("$", hasSize(1)));
    }

    @Test
    void nobodyCanCloseTheSessionOfAnotherPerson() throws Exception {
        var nerea = people.signedIn("Nerea");
        var jon = people.signedIn("Jon");
        List<String> session =
                JsonPath.read(nerea.get(SESSIONS).andReturn().getResponse().getContentAsString(), "$[*].id");

        jon.delete(SESSIONS + "/" + session.getFirst());

        nerea.get(SESSIONS).andExpect(status().isOk());
    }

    @Test
    void theListDoesNotGiveAwayWhatOpensTheSession() throws Exception {
        var nerea = people.signedIn("Nerea");
        var answer = nerea.get(SESSIONS).andReturn().getResponse().getContentAsString();

        var real = database.sql("select session_id from spring_session where principal_name = ?")
                .param(nerea.id.toString())
                .query(String.class)
                .single();

        assertThat(answer).doesNotContain(real);
    }

    @Test
    void aSessionOnlyKeepsTexts() throws Exception {
        var nerea = people.signedIn("Nerea");

        var saved = database.sql("select encode(attribute_bytes, 'escape') from spring_session_attributes a"
                        + " join spring_session s on s.primary_id = a.session_primary_id where principal_name = ?")
                .param(nerea.id.toString())
                .query(String.class)
                .list();

        assertThat(saved).hasSize(3).noneMatch(value -> value.contains("org.springframework"));
    }

    private Browser anotherDeviceOf(People.Person person) throws Exception {
        var device = people.browser();
        People.signIn(device, person.email, People.PASSWORD).andExpect(status().isOk());
        return device;
    }
}
