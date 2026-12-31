package io.github.aldepe.taverna.identity.domain;

import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.Texts;
import java.time.Instant;
import java.util.Objects;

/**
 * Somebody who can sign in. The keeper is the one who has Taverna in their PC. The hash of the password is kept apart, so
 * that it does not travel around with this.
 */
public record Account(AccountId id, EmailAddress email, String name, Instant createdAt, boolean keeper) {

    public static final int MAX_NAME_LENGTH = 40;

    public Account {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(email, "email");
        Objects.requireNonNull(createdAt, "createdAt");
        name = cleanName(name);
    }

    public Account withName(String newName) {
        return new Account(id, email, newName, createdAt, keeper);
    }

    public Account asKeeper() {
        return new Account(id, email, name, createdAt, true);
    }

    static String cleanName(String name) {
        return Texts.name(name, MAX_NAME_LENGTH, AccountProblem.NAME_NOT_VALID);
    }
}
