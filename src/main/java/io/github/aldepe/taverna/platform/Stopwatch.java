package io.github.aldepe.taverna.platform;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import java.time.Duration;
import org.springframework.stereotype.Component;

/**
 * How long people wait for an answer, whether they have asked with a request or with a command of the table. What takes as
 * long as their connection says, such as an image, does not count.
 */
@Component
public final class Stopwatch {

    public static final String ANSWERS = "taverna.answers";
    public static final String MESSAGES = "taverna.messages";

    /** What came before this is not how it goes now. */
    private static final Duration NOW = Duration.ofMinutes(5);

    private static final int PARTS_OF_NOW = 5;

    private final Timer answers;
    private final Counter messages;

    Stopwatch(MeterRegistry meters) {
        this.answers = Timer.builder(ANSWERS)
                .publishPercentiles(0.5, 0.95, 0.99)
                .distributionStatisticExpiry(NOW)
                .distributionStatisticBufferLength(PARTS_OF_NOW)
                .register(meters);
        this.messages = Counter.builder(MESSAGES).register(meters);
    }

    public void answered(Duration after) {
        answers.record(after);
    }

    /** Somebody at a table has been told something. */
    public void told() {
        messages.increment();
    }
}
