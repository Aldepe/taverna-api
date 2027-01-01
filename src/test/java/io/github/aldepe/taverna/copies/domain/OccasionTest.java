package io.github.aldepe.taverna.copies.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class OccasionTest {

    private static final Instant NOW = Instant.parse("2026-12-31T23:00:00Z");
    /** The one of the copies of {@link KeepingTest}. */
    private static final String THE_SAME = "7";

    private static final String SOMETHING_NEW = "8";
    private static final boolean PLAYING = true;
    private static final boolean NOBODY = false;

    private static Optional<Copy> made(Duration ago) {
        return Optional.of(KeepingTest.copy(NOW.minus(ago), CopyReason.DAY));
    }

    private static Optional<Instant> left(Duration ago) {
        return Optional.of(NOW.minus(ago));
    }

    @Test
    void withNothingNewThereIsNoNeed() {
        assertThat(Occasion.now(made(Duration.ofDays(20)), THE_SAME, NOBODY, left(Duration.ofHours(1)), NOW))
                .isEmpty();
    }

    @Test
    void theFirstOneDoesNotWait() {
        assertThat(Occasion.now(Optional.empty(), SOMETHING_NEW, NOBODY, Optional.empty(), NOW))
                .contains(CopyReason.DAY);
    }

    @Test
    void afterAGameItWaitsTenMinutesInCaseTheyComeBack() {
        var last = made(Duration.ofHours(3));

        assertThat(Occasion.now(last, SOMETHING_NEW, NOBODY, left(Duration.ofMinutes(9)), NOW))
                .isEmpty();
        assertThat(Occasion.now(last, SOMETHING_NEW, NOBODY, left(Duration.ofMinutes(10)), NOW))
                .contains(CopyReason.EVENING);
    }

    @Test
    void theOneOfThatGameIsOnlyMadeOnce() {
        assertThat(Occasion.now(made(Duration.ofMinutes(20)), SOMETHING_NEW, NOBODY, left(Duration.ofMinutes(30)), NOW))
                .isEmpty();
    }

    @Test
    void aLongEveningLosesAnHourAtMost() {
        assertThat(Occasion.now(made(Duration.ofMinutes(59)), SOMETHING_NEW, PLAYING, Optional.empty(), NOW))
                .isEmpty();
        assertThat(Occasion.now(made(Duration.ofMinutes(60)), SOMETHING_NEW, PLAYING, Optional.empty(), NOW))
                .contains(CopyReason.LONG);
    }

    @Test
    void whatSomebodyPreparesAloneIsSavedOnceADay() {
        assertThat(Occasion.now(made(Duration.ofHours(23)), SOMETHING_NEW, NOBODY, Optional.empty(), NOW))
                .isEmpty();
        assertThat(Occasion.now(made(Duration.ofHours(24)), SOMETHING_NEW, NOBODY, Optional.empty(), NOW))
                .contains(CopyReason.DAY);
    }
}
