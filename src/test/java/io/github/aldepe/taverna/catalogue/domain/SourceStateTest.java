package io.github.aldepe.taverna.catalogue.domain;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.aldepe.taverna.catalogue.domain.SourceState.SourceTrouble;
import java.time.Duration;
import java.time.Instant;
import org.junit.jupiter.api.Test;

class SourceStateTest {

    private static final Instant MONDAY = Instant.parse("2026-12-28T20:00:00Z");

    private static Instant after(Duration time) {
        return MONDAY.plus(time);
    }

    @Test
    void theApiIsNotAskedTwiceInARow() {
        var state = SourceState.beginning(SourceId.of(EntrySource.PUBLIC_API), MONDAY);
        assertThat(state.canBegin(after(Duration.ofHours(1))))
                .as("while it is running")
                .isFalse();

        var done = state.done(after(Duration.ofSeconds(5)), "", 0);
        assertThat(done.canBegin(after(Duration.ofSeconds(30)))).isFalse();
        assertThat(done.canBegin(after(Duration.ofMinutes(1)))).isTrue();
    }

    @Test
    void theDocumentIsAtHandAndDoesNotHaveToWait() {
        var failed = SourceState.beginning(SourceId.of(EntrySource.SRD), MONDAY)
                .failed(after(Duration.ofSeconds(1)), SourceTrouble.INTERRUPTED);

        assertThat(failed.canBegin(after(Duration.ofSeconds(2)))).isTrue();
    }

    @Test
    void itIsOldAfterAWeek() {
        var done = SourceState.beginning(SourceId.of(EntrySource.PUBLIC_API), MONDAY)
                .done(MONDAY, "", 0);

        assertThat(done.isOld(after(Duration.ofDays(6)))).isFalse();
        assertThat(done.isOld(after(Duration.ofDays(8)))).isTrue();
    }

    @Test
    void whenItFailsItTriesAgainTheNextDayAndRemembersWhenItWorked() {
        var failed = SourceState.beginning(SourceId.of(EntrySource.PUBLIC_API), MONDAY)
                .done(MONDAY, "one", 3)
                .again(after(Duration.ofDays(8)))
                .failed(after(Duration.ofDays(8)), SourceTrouble.UNREACHABLE);

        assertThat(failed.succeededAt()).contains(MONDAY);
        assertThat(failed.added()).isEqualTo(3);
        assertThat(failed.edition()).isEqualTo("one");
        assertThat(failed.isOld(after(Duration.ofDays(8).plusHours(6)))).isFalse();
        assertThat(failed.isOld(after(Duration.ofDays(9).plusHours(1)))).isTrue();
    }
}
