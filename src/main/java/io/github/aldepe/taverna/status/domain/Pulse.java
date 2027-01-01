package io.github.aldepe.taverna.status.domain;

import java.time.Duration;
import java.time.Instant;
import java.util.Objects;

/**
 * How Taverna was going at some moment.
 *
 * @param here how many people had a campaign open
 * @param messages what they were told since the one before
 * @param processor how much of the PC it was using, of each hundred
 * @param memory in bytes
 * @param database what the database took to answer, in milliseconds
 */
public record Pulse(
        Instant at, Speed speed, int here, int messages, int failures, double processor, long memory, double database) {

    public static final Duration EVERY = Duration.ofMinutes(5);
    public static final Duration KEPT = Duration.ofDays(30);

    public Pulse {
        Objects.requireNonNull(at, "at");
        Objects.requireNonNull(speed, "speed");
    }
}
