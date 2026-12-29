package io.github.aldepe.taverna.shared;

import java.util.Objects;
import java.util.UUID;

/** Who somebody is, for the modules that keep something of theirs. */
public record AccountId(UUID value) {

    public AccountId {
        Objects.requireNonNull(value, "value");
    }

    public static AccountId random() {
        return new AccountId(UUID.randomUUID());
    }

    @Override
    public String toString() {
        return value.toString();
    }
}
