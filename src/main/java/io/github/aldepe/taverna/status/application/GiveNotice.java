package io.github.aldepe.taverna.status.application;

import io.github.aldepe.taverna.status.Trouble;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.EnumMap;
import java.util.Map;
import java.util.Set;

/** Tells each trouble when it begins, and once a day as long as it is there. It is not for what only has to be read. */
public class GiveNotice {

    private static final Duration UNTIL_IT_IS_REPEATED = Duration.ofHours(24);

    private final NoticePort notices;
    private final Clock clock;
    private final Map<Trouble, Instant> told = new EnumMap<>(Trouble.class);

    public GiveNotice(NoticePort notices, Clock clock) {
        this.notices = notices;
        this.clock = clock;
    }

    /** Always from the same thread. */
    public void about(Set<Trouble> troubles) {
        told.keySet().retainAll(troubles);
        var now = clock.instant();
        for (var trouble : troubles) {
            var before = told.get(trouble);
            var isTime = before == null || Duration.between(before, now).compareTo(UNTIL_IT_IS_REPEATED) >= 0;
            if (trouble != Trouble.FAILURES && isTime) {
                notices.show(trouble);
                told.put(trouble, now);
            }
        }
    }
}
