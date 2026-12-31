package io.github.aldepe.taverna.failures.domain;

import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Objects;
import java.util.random.RandomGenerator;

/**
 * Something that has failed, once or many times.
 *
 * @param last the last time that it happened
 * @param seen whether somebody has looked at it since then
 */
public record Failure(String code, Mishap last, Instant firstAt, Instant lastAt, int times, boolean seen) {

    /** What has not happened again in this time is forgotten. */
    public static final Duration KEPT = Duration.ofDays(30);

    /** Without the letters and the figures that look or sound like others, nor vowels that could end up in a word. */
    private static final String LETTERS = "CDFGHJKLMNPQRTVWXYZ23479";

    private static final int LENGTH = 4;
    private static final RandomGenerator RANDOM = new SecureRandom();

    public Failure {
        Objects.requireNonNull(code, "code");
        Objects.requireNonNull(last, "last");
        Objects.requireNonNull(firstAt, "firstAt");
        Objects.requireNonNull(lastAt, "lastAt");
    }

    /** Short, because people have to read it aloud to somebody. */
    public static String newCode() {
        var code = new StringBuilder(LENGTH);
        for (var i = 0; i < LENGTH; i++) {
            code.append(LETTERS.charAt(RANDOM.nextInt(LETTERS.length())));
        }
        return code.toString();
    }
}
