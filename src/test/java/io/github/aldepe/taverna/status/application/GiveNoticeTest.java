package io.github.aldepe.taverna.status.application;

import static io.github.aldepe.taverna.status.Trouble.FAILURES;
import static io.github.aldepe.taverna.status.Trouble.LITTLE_DISK;
import static io.github.aldepe.taverna.status.Trouble.NO_COPY;
import static org.assertj.core.api.Assertions.assertThat;

import io.github.aldepe.taverna.status.Trouble;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.InstantSource;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

class GiveNoticeTest {

    private Instant now = Instant.parse("2026-12-31T18:00:00Z");
    private final List<Trouble> shown = new ArrayList<>();
    private final InstantSource source = () -> now;
    private final Clock clock = source.withZone(ZoneOffset.UTC);
    private final GiveNotice giveNotice = new GiveNotice(shown::add, clock);

    @Test
    void eachTroubleIsToldOnceUntilADayHasPassed() {
        giveNotice.about(Set.of(NO_COPY));
        giveNotice.about(Set.of(NO_COPY, LITTLE_DISK));
        assertThat(shown).containsExactly(NO_COPY, LITTLE_DISK);

        now = now.plus(Duration.ofHours(24));
        giveNotice.about(Set.of(NO_COPY));

        assertThat(shown).containsExactly(NO_COPY, LITTLE_DISK, NO_COPY);
    }

    @Test
    void ifItGoesAwayAndComesBackItIsToldAgain() {
        giveNotice.about(Set.of(NO_COPY));
        giveNotice.about(Set.of());
        giveNotice.about(Set.of(NO_COPY));

        assertThat(shown).containsExactly(NO_COPY, NO_COPY);
    }

    @Test
    void aFailureOnlyWaitsInItsPage() {
        giveNotice.about(Set.of(FAILURES));

        assertThat(shown).isEmpty();
    }
}
