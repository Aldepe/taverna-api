package io.github.aldepe.taverna.status.application;

import io.github.aldepe.taverna.status.domain.Outside;
import java.time.Clock;
import java.time.Duration;

/**
 * Sees from time to time whether somebody can come in from the Internet. The door is opened after the server, and it can
 * also fail only for a moment, so as long as nobody can come in it is tried again every time.
 */
public class LookFromOutside {

    private static final Duration WHEN_ALL_IS_WELL = Duration.ofMinutes(10);

    private final OutsidePort outside;
    private final Clock clock;

    public LookFromOutside(OutsidePort outside, Clock clock) {
        this.outside = outside;
        this.clock = clock;
    }

    /** Every minute. */
    public void execute() {
        if (!outside.last().filter(this::isStillTrue).isPresent()) {
            outside.tryIt();
        }
    }

    private boolean isStillTrue(Outside last) {
        return last.isOpen() && Duration.between(last.at(), clock.instant()).compareTo(WHEN_ALL_IS_WELL) < 0;
    }
}
