package io.github.aldepe.taverna.failures.application;

import io.github.aldepe.taverna.failures.domain.Failure;
import io.github.aldepe.taverna.failures.domain.Mishap;
import io.github.aldepe.taverna.shared.UseCase;
import java.time.Clock;

/** Writes down what nobody expected, and gives back its code. */
@UseCase
public class WriteFailure {

    private final FailureRepositoryPort failures;
    private final Clock clock;

    public WriteFailure(FailureRepositoryPort failures, Clock clock) {
        this.failures = failures;
        this.clock = clock;
    }

    public String execute(Mishap mishap) {
        var now = clock.instant();
        failures.forgetBefore(now.minus(Failure.KEPT));
        return failures.add(mishap, Failure.newCode(), now);
    }
}
