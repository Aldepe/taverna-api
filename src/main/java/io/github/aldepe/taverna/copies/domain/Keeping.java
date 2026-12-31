package io.github.aldepe.taverna.copies.domain;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.IsoFields;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Function;

/**
 * Which copies are worth their place: all the ones of the last day, one of each day for two weeks, and one of each week for
 * two months. The ones that somebody asked for, and the ones of before an update, stay longer.
 */
public final class Keeping {

    private static final Duration ALL = Duration.ofDays(1);
    private static final Duration ONE_A_DAY = Duration.ofDays(14);
    private static final Duration ONE_A_WEEK = Duration.ofDays(60);
    private static final Duration ON_PURPOSE = Duration.ofDays(180);

    private Keeping() {}

    /** The last one always stays, however old it is. */
    public static List<Copy> notWorthKeeping(Collection<Copy> copies, Instant now, ZoneId zone) {
        var newestFirst = copies.stream()
                .sorted(Comparator.comparing(Copy::madeAt).reversed())
                .toList();
        var kept = new HashSet<Copy>();
        newestFirst.stream().limit(1).forEach(kept::add);
        for (var copy : newestFirst) {
            var age = Duration.between(copy.madeAt(), now);
            if (age.compareTo(ALL) <= 0 || isOnPurpose(copy) && age.compareTo(ON_PURPOSE) <= 0) {
                kept.add(copy);
            }
        }
        keepTheLastOfEach(newestFirst, kept, now, ONE_A_DAY, copy -> dayOf(copy, zone));
        keepTheLastOfEach(newestFirst, kept, now, ONE_A_WEEK, copy -> weekOf(copy, zone));
        return newestFirst.stream().filter(copy -> !kept.contains(copy)).toList();
    }

    private static boolean isOnPurpose(Copy copy) {
        return switch (copy.reason()) {
            case HAND, UPDATE, RESTORE -> true;
            case EVENING, DAY, LONG, STOP -> false;
        };
    }

    private static void keepTheLastOfEach(
            List<Copy> newestFirst, Set<Copy> kept, Instant now, Duration during, Function<Copy, Object> group) {
        var seen = new HashSet<>();
        newestFirst.stream()
                .filter(copy -> Duration.between(copy.madeAt(), now).compareTo(during) <= 0)
                .filter(copy -> seen.add(group.apply(copy)))
                .forEach(kept::add);
    }

    private static LocalDate dayOf(Copy copy, ZoneId zone) {
        return copy.madeAt().atZone(zone).toLocalDate();
    }

    private static List<Integer> weekOf(Copy copy, ZoneId zone) {
        var day = dayOf(copy, zone);
        return List.of(day.get(IsoFields.WEEK_BASED_YEAR), day.get(IsoFields.WEEK_OF_WEEK_BASED_YEAR));
    }
}
