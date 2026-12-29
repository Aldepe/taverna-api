package io.github.aldepe.taverna.platform;

import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.assertj.core.api.Assertions.assertThatNoException;

import java.util.concurrent.atomic.AtomicLong;
import org.junit.jupiter.api.Test;

class AttemptLimiterTest {

    private final AtomicLong time = new AtomicLong();
    private final AttemptLimiter attempts = new AttemptLimiter(time::get);

    @Test
    void eachThingHasItsOwnCount() {
        attempts.count("a", 1);

        refused("a");
        allowed("b");
    }

    @Test
    void isForgottenAfterAWhileEvenIfSomebodyKeepsTrying() {
        attempts.count("a", 1);
        time.addAndGet(AttemptLimiter.WINDOW.toNanos() / 2);
        refused("a");

        time.addAndGet(AttemptLimiter.WINDOW.toNanos() / 2 + 1);

        allowed("a");
    }

    @Test
    void canBeForgottenOnPurpose() {
        attempts.count("a", 1);
        attempts.forget("a");

        allowed("a");
    }

    private void allowed(String what) {
        assertThatNoException().isThrownBy(() -> attempts.count(what, 1));
    }

    private void refused(String what) {
        assertThatExceptionOfType(TooManyAttemptsException.class).isThrownBy(() -> attempts.count(what, 1));
    }
}
