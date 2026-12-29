package io.github.aldepe.taverna.identity.domain;

import java.time.Duration;
import java.time.Instant;
import java.util.Objects;

/** A link sent by email. Whoever opens it has shown that they read what arrives at that address. */
public record EmailLink(Purpose purpose, EmailAddress email, Instant expiresAt) {

    public static final Duration DURATION = Duration.ofHours(1);

    public enum Purpose {
        CREATE_ACCOUNT,
        RESET_PASSWORD
    }

    public EmailLink {
        Objects.requireNonNull(purpose, "purpose");
        Objects.requireNonNull(email, "email");
        Objects.requireNonNull(expiresAt, "expiresAt");
    }

    public static EmailLink sentAt(Instant now, Purpose purpose, EmailAddress email) {
        return new EmailLink(purpose, email, now.plus(DURATION));
    }

    public boolean worksAt(Instant now) {
        return now.isBefore(expiresAt);
    }
}
