package io.github.aldepe.taverna.status.domain;

import java.time.Instant;

/**
 * Taverna closed without anybody asking it to.
 *
 * @param at the last time that it was seen working
 * @param backAt when it was started again
 */
public record Fall(Instant at, Instant backAt) {}
