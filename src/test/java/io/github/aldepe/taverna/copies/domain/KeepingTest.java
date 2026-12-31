package io.github.aldepe.taverna.copies.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.util.List;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

class KeepingTest {

    private static final ZoneId MADRID = ZoneId.of("Europe/Madrid");
    private static final Instant NOW = Instant.parse("2026-12-31T20:00:00Z");

    static Copy copy(Instant madeAt, CopyReason reason) {
        return new Copy(madeAt.toString(), madeAt, reason, true, "7", 10, List.of(), true, false);
    }

    private static Copy ago(Duration ago) {
        return copy(NOW.minus(ago), CopyReason.EVENING);
    }

    private static List<Copy> forgotten(List<Copy> copies) {
        return Keeping.notWorthKeeping(copies, NOW, MADRID);
    }

    @Test
    void allTheOnesOfTheLastDayStay() {
        var copies =
                IntStream.range(0, 24).mapToObj(i -> ago(Duration.ofHours(i))).toList();

        assertThat(forgotten(copies)).isEmpty();
    }

    @Test
    void thenOnlyTheLastOneOfEachDay() {
        var early = copy(Instant.parse("2026-12-28T17:00:00Z"), CopyReason.LONG);
        var late = copy(Instant.parse("2026-12-28T21:00:00Z"), CopyReason.EVENING);
        // In Madrid it is already the next day.
        var afterMidnight = copy(Instant.parse("2026-12-28T23:30:00Z"), CopyReason.EVENING);

        assertThat(forgotten(List.of(early, late, afterMidnight))).containsExactly(early);
    }

    @Test
    void andThenOnlyTheLastOneOfEachWeek() {
        var everyDay =
                IntStream.range(0, 100).mapToObj(i -> ago(Duration.ofDays(i))).toList();

        var kept = everyDay.stream()
                .filter(copy -> !forgotten(everyDay).contains(copy))
                .toList();

        assertThat(kept).hasSizeBetween(20, 23).startsWith(everyDay.get(0), everyDay.get(1));
        assertThat(kept).allMatch(copy -> Duration.between(copy.madeAt(), NOW).toDays() <= 60);
    }

    @Test
    void whatSomebodyAskedForStaysLonger() {
        var asked = copy(NOW.minus(Duration.ofDays(90)), CopyReason.HAND);
        var beforeAnUpdate = copy(NOW.minus(Duration.ofDays(91)), CopyReason.UPDATE);
        var longAgo = copy(NOW.minus(Duration.ofDays(200)), CopyReason.HAND);
        var byItself = copy(NOW.minus(Duration.ofDays(92)), CopyReason.DAY);

        assertThat(forgotten(List.of(asked, beforeAnUpdate, longAgo, byItself, ago(Duration.ZERO))))
                .containsExactly(byItself, longAgo);
    }

    @Test
    void theLastOneIsNeverForgotten() {
        var only = ago(Duration.ofDays(700));

        assertThat(forgotten(List.of(only))).isEmpty();
        assertThat(forgotten(List.of())).isEmpty();
    }
}
