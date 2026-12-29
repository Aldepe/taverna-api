package io.github.aldepe.taverna.identity.infrastructure.session;

import java.time.Instant;
import java.util.UUID;

/** A browser where an account is signed in. */
public record OpenSession(UUID id, String browser, Instant signedInAt, Instant lastUsedAt) {}
