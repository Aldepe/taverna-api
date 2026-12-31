package io.github.aldepe.taverna.copies.domain;

import java.time.Duration;
import java.time.Instant;
import java.util.Optional;

/** When it is time to make a copy. Nobody should have to remember it. */
public final class Occasion {

    /** Somebody may only have closed the wrong tab. */
    private static final Duration SINCE_THEY_LEFT = Duration.ofMinutes(10);

    private static final Duration A_DAY = Duration.ofHours(24);

    /** The most that can be lost in an evening. */
    private static final Duration IN_A_LONG_EVENING = Duration.ofHours(1);

    private Occasion() {}

    /**
     * @param last the last copy, if there is one
     * @param mark what the database says now
     * @param someoneIsHere whether somebody has a campaign open
     * @param emptySince when the last one left, if anybody has come since the server was started
     */
    public static Optional<CopyReason> now(
            Optional<Copy> last, String mark, boolean someoneIsHere, Optional<Instant> emptySince, Instant now) {
        if (last.filter(copy -> copy.mark().equals(mark)).isPresent()) {
            return Optional.empty();
        }
        var age = last.map(copy -> Duration.between(copy.madeAt(), now));
        if (someoneIsHere) {
            return isOlder(age, IN_A_LONG_EVENING) ? Optional.of(CopyReason.LONG) : Optional.empty();
        }
        var theyHaveLeft = emptySince.filter(
                when -> last.filter(copy -> !copy.madeAt().isBefore(when)).isEmpty());
        if (theyHaveLeft.isPresent()) {
            return Duration.between(theyHaveLeft.get(), now).compareTo(SINCE_THEY_LEFT) >= 0
                    ? Optional.of(CopyReason.EVENING)
                    : Optional.empty();
        }
        return isOlder(age, A_DAY) ? Optional.of(CopyReason.DAY) : Optional.empty();
    }

    private static boolean isOlder(Optional<Duration> age, Duration than) {
        return age.isEmpty() || age.get().compareTo(than) >= 0;
    }
}
