package io.github.aldepe.taverna.identity.application;

import io.github.aldepe.taverna.identity.domain.Account;
import io.github.aldepe.taverna.identity.domain.EmailAddress;
import io.github.aldepe.taverna.identity.domain.EmailLink;
import io.github.aldepe.taverna.shared.AccountId;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/** The world outside the use cases, kept in memory. */
final class Doubles {

    final Accounts accounts = new Accounts();
    final Links links = new Links();
    final Mail mail = new Mail();
    final Passwords passwords = new Passwords();
    final Sessions sessions = new Sessions();
    final MovingClock clock = new MovingClock();

    static final class Accounts implements AccountRepositoryPort {

        final Map<AccountId, Account> saved = new HashMap<>();
        final Map<AccountId, String> hashes = new HashMap<>();

        Account has(String email, String password) {
            var account = new Account(AccountId.random(), new EmailAddress(email), "Nerea", Instant.EPOCH, false);
            add(account, "hash of " + password);
            return account;
        }

        @Override
        public boolean isEmpty() {
            return saved.isEmpty();
        }

        @Override
        public boolean isEmptyAndStaysSo() {
            return isEmpty();
        }

        @Override
        public Optional<Account> find(AccountId id) {
            return Optional.ofNullable(saved.get(id));
        }

        @Override
        public Optional<Account> find(EmailAddress email) {
            return saved.values().stream()
                    .filter(account -> account.email().equals(email))
                    .findFirst();
        }

        @Override
        public void add(Account account, String passwordHash) {
            saved.put(account.id(), account);
            hashes.put(account.id(), passwordHash);
        }

        @Override
        public void rename(AccountId id, String name) {
            saved.computeIfPresent(id, (key, account) -> account.withName(name));
        }

        @Override
        public Optional<String> passwordHashOf(AccountId id) {
            return Optional.ofNullable(hashes.get(id));
        }

        @Override
        public void changePasswordHash(AccountId id, String passwordHash) {
            hashes.put(id, passwordHash);
        }

        @Override
        public void delete(AccountId id) {
            saved.remove(id);
            hashes.remove(id);
        }
    }

    static final class Links implements EmailLinkRepositoryPort {

        final Map<String, EmailLink> saved = new HashMap<>();

        @Override
        public void add(String secretHash, EmailLink link) {
            saved.put(secretHash, link);
        }

        @Override
        public Optional<EmailLink> find(String secretHash) {
            return Optional.ofNullable(saved.get(secretHash));
        }

        @Override
        public boolean use(String secretHash) {
            return saved.remove(secretHash) != null;
        }

        @Override
        public void deleteLike(EmailLink link) {
            saved.values()
                    .removeIf(other ->
                            other.purpose() == link.purpose() && other.email().equals(link.email()));
        }

        @Override
        public void deleteExpired(Instant now) {
            saved.values().removeIf(link -> !link.worksAt(now));
        }
    }

    static final class Mail implements AccountMailPort {

        final List<String> sent = new ArrayList<>();
        String lastSecret;

        @Override
        public void sendLinkToCreateAccount(EmailAddress to, String secret, String invitation) {
            sent.add("create " + to + " " + invitation);
            lastSecret = secret;
        }

        @Override
        public void sayThereIsAnAccountAlready(EmailAddress to, String invitation) {
            sent.add("already " + to + " " + invitation);
        }

        @Override
        public void sendLinkToResetPassword(EmailAddress to, String secret) {
            sent.add("reset " + to);
            lastSecret = secret;
        }
    }

    static final class Passwords implements PasswordHasherPort {

        int comparisons;

        @Override
        public String hash(String password) {
            return "hash of " + password;
        }

        @Override
        public boolean matches(String password, String hash) {
            comparisons++;
            return hash(password).equals(hash);
        }
    }

    static final class Sessions implements OpenSessionsPort {

        final List<String> closed = new ArrayList<>();

        @Override
        public void closeAll(AccountId account) {
            closed.add("all of " + account);
        }

        @Override
        public void closeAllExcept(AccountId account, UUID session) {
            closed.add("all of " + account + " except " + session);
        }
    }

    static final class MovingClock extends Clock {

        private Instant now = Instant.parse("2026-12-29T18:00:00Z");

        void advance(Duration time) {
            now = now.plus(time);
        }

        @Override
        public Instant instant() {
            return now;
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }
    }
}
