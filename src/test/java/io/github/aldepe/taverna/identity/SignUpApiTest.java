package io.github.aldepe.taverna.identity;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.emptyString;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import io.github.aldepe.taverna.Browser;
import io.github.aldepe.taverna.IntegrationTest;
import io.github.aldepe.taverna.Mailbox;
import io.github.aldepe.taverna.People;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.Executors;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.web.servlet.MockMvc;

/** From the first message to being signed in, with a real database and a real mail server. */
@IntegrationTest
class SignUpApiTest {

    private static final String PASSWORD = "tres tristes trasgos";

    @Autowired
    MockMvc mvc;

    @Autowired
    People people;

    @Autowired
    Mailbox mailbox;

    @Autowired
    JdbcClient database;

    private final String email = "nerea-" + UUID.randomUUID() + "@example.com";

    @BeforeEach
    void aNewTaverna() {
        people.forgetEveryone();
    }

    @Test
    void theFirstAccountIsCreatedWithTheLinkOfTheMessage() throws Exception {
        var browser = people.browser();
        browser.get("/api/v1/session")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.account").doesNotExist())
                .andExpect(jsonPath("$.firstAccount").value(true));

        request(browser, email);
        var message = mailbox.lastFor(email);
        assertThat(message.Subject()).isEqualTo("Termina de crear tu cuenta");
        assertThat(message.link()).startsWith("http://192.168.1.20:8100/cuenta-nueva#");
        assertThat(message.HTML()).contains(message.link());

        browser.post("/api/v1/email-links/check", Map.of("secret", message.secret()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.purpose").value("CREATE_ACCOUNT"))
                .andExpect(jsonPath("$.email").value(email));
        create(browser, message.secret())
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.name").value("Nerea"));

        browser.get("/api/v1/session")
                .andExpect(jsonPath("$.account.email").value(email))
                .andExpect(jsonPath("$.firstAccount").value(false));
        People.signIn(people.browser(), email.toUpperCase(java.util.Locale.ROOT), PASSWORD)
                .andExpect(status().isOk());
    }

    /** Whoever has installed Taverna goes first, and not the first one who finds it on the Internet. */
    @Test
    void theFirstAccountIsNotForSomebodyFromOutside() throws Exception {
        var stranger = new Browser(mvc, "203.0.113.7");
        stranger.get("/api/v1/session").andExpect(jsonPath("$.firstAccount").value(false));

        stranger.post("/api/v1/sign-ups", Map.of("email", email))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.reason").value("INVITATION_NEEDED"));
        people.browser()
                .get("/api/v1/session")
                .andExpect(jsonPath("$.firstAccount").value(true));
    }

    @Test
    void nobodyElseGetsInWithoutAnInvitation() throws Exception {
        people.account("Jon");

        people.browser()
                .post("/api/v1/sign-ups", Map.of("email", email))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.reason").value("INVITATION_NEEDED"));
        people.browser()
                .post("/api/v1/sign-ups", Map.of("email", email, "invitation", "made-up"))
                .andExpect(status().isForbidden());

        assertThat(mailbox.countFor(email)).isZero();
    }

    @Test
    void aLinkOnlyWorksOnceEvenIfItIsOpenedTwiceAtTheSameTime() throws Exception {
        request(people.browser(), email);
        var secret = mailbox.lastFor(email).secret();

        var answers = atTheSameTime(
                () -> create(people.browser(), secret).andReturn().getResponse().getStatus(),
                () -> create(people.browser(), secret).andReturn().getResponse().getStatus());

        assertThat(answers).containsOnlyOnce(201);
        assertThat(count("account")).isEqualTo(1);
    }

    @Test
    void onlyOnePersonCanBeTheFirst() throws Exception {
        var other = "jon-" + UUID.randomUUID() + "@example.com";
        request(people.browser(), email);
        request(people.browser(), other);
        var secret = mailbox.lastFor(email).secret();
        var otherSecret = mailbox.lastFor(other).secret();

        var answers = atTheSameTime(
                () -> create(people.browser(), secret).andReturn().getResponse().getStatus(),
                () -> create(people.browser(), otherSecret)
                        .andReturn()
                        .getResponse()
                        .getStatus());

        assertThat(answers).containsExactlyInAnyOrder(201, 403);
    }

    @Test
    void theDatabaseDoesNotHaveTheSecretOfTheLinkNorThePassword() throws Exception {
        request(people.browser(), email);
        var secret = mailbox.lastFor(email).secret();
        assertThat(database.sql("select l::text from email_link l")
                        .query(String.class)
                        .single())
                .contains(email)
                .doesNotContain(secret);

        create(people.browser(), secret).andExpect(status().isCreated());

        assertThat(database.sql("select a::text from account a")
                        .query(String.class)
                        .single())
                .contains("$argon2id$")
                .doesNotContain("trasgos");
    }

    @Test
    void theAnswerDoesNotSayWhetherThereIsAnAccount() throws Exception {
        request(people.browser(), email);
        create(people.browser(), mailbox.lastFor(email).secret()).andExpect(status().isCreated());

        // Asking again needs an invitation now, and without one it is refused before looking at the address.
        for (var address : List.of(email, "nobody-" + UUID.randomUUID() + "@example.com")) {
            people.browser()
                    .post("/api/v1/sign-ups", Map.of("email", address))
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.reason").value("INVITATION_NEEDED"));
        }
    }

    private static void request(Browser browser, String email) throws Exception {
        browser.post("/api/v1/sign-ups", Map.of("email", email))
                .andExpect(status().isAccepted())
                .andExpect(content().string(emptyString()));
    }

    private static org.springframework.test.web.servlet.ResultActions create(Browser browser, String secret)
            throws Exception {
        return browser.post("/api/v1/accounts", Map.of("secret", secret, "name", "Nerea", "password", PASSWORD));
    }

    private long count(String table) {
        return database.sql("select count(*) from " + table).query(Long.class).single();
    }

    @SafeVarargs
    private static List<Integer> atTheSameTime(Callable<Integer>... actions) throws Exception {
        try (var threads = Executors.newFixedThreadPool(actions.length)) {
            return threads.invokeAll(List.of(actions)).stream()
                    .map(answer -> {
                        try {
                            return answer.get();
                        } catch (Exception error) {
                            throw new AssertionError(error);
                        }
                    })
                    .toList();
        }
    }
}
