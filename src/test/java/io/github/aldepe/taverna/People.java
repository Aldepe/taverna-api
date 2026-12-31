package io.github.aldepe.taverna;

import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import io.github.aldepe.taverna.identity.application.AccountRepositoryPort;
import io.github.aldepe.taverna.identity.application.PasswordHasherPort;
import io.github.aldepe.taverna.identity.domain.Account;
import io.github.aldepe.taverna.identity.domain.EmailAddress;
import io.github.aldepe.taverna.shared.AccountId;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.boot.test.context.TestComponent;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.support.TransactionTemplate;

/** People who already have an account, for the tests that begin after that. */
@TestComponent
public class People {

    public static final String PASSWORD = "un mimic en el desván";

    private final MockMvc mvc;
    private final AccountRepositoryPort accounts;
    private final TransactionTemplate transaction;
    private final JdbcClient database;
    private final String passwordHash;

    People(
            MockMvc mvc,
            AccountRepositoryPort accounts,
            PasswordHasherPort passwords,
            TransactionTemplate transaction,
            JdbcClient database) {
        this.mvc = mvc;
        this.accounts = accounts;
        this.transaction = transaction;
        this.database = database;
        this.passwordHash = passwords.hash(PASSWORD);
    }

    public static class Person extends Browser {

        public final AccountId id;
        public final String email;
        public final String name;

        Person(MockMvc mvc, Account account) {
            super(mvc);
            this.id = account.id();
            this.email = account.email().value();
            this.name = account.name();
        }
    }

    public Person signedIn(String name) throws Exception {
        var person = new Person(mvc, account(name));
        signIn(person, person.email, PASSWORD).andExpect(status().isOk());
        return person;
    }

    /** Whoever has Taverna in their PC. There is only one, so another one leaves its place. */
    public Person keeper(String name) throws Exception {
        var person = signedIn(name);
        database.sql("update account set keeper = false where keeper").update();
        database.sql("update account set keeper = true where id = :id")
                .param("id", person.id.value())
                .update();
        return person;
    }

    public Account account(String name) {
        var email = new EmailAddress(UUID.randomUUID() + "@example.com");
        var account = new Account(AccountId.random(), email, name, Instant.now(), false);
        transaction.executeWithoutResult(status -> accounts.add(account, passwordHash));
        return account;
    }

    /** Somebody who has never been here, or the same person in another device. */
    public MockMvc mvc() {
        return mvc;
    }

    public Browser browser() {
        return new Browser(mvc);
    }

    public static org.springframework.test.web.servlet.ResultActions signIn(
            Browser browser, String email, String password) throws Exception {
        return browser.post("/api/v1/session", Map.of("email", email, "password", password));
    }

    /** As if Taverna had just been installed. */
    public void forgetEveryone() {
        // Not with "truncate": it would also take away the catalogue, where some monsters belong to somebody.
        for (var table : List.of("email_link", "spring_session", "campaign", "account")) {
            database.sql("delete from " + table).update();
        }
    }
}
