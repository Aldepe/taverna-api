package io.github.aldepe.taverna.failures.application;

import io.github.aldepe.taverna.failures.domain.Failure;
import io.github.aldepe.taverna.failures.domain.Mishap;
import java.time.Instant;
import java.util.List;

public interface FailureRepositoryPort {

    /**
     * If it had already happened, it counts one more and keeps its code.
     *
     * @return the code that it has, which is not the new one when it had already happened
     */
    String add(Mishap mishap, String newCode, Instant now);

    /** The last one that happened goes first. */
    List<Failure> last(int most);

    int countUnseen();

    /** How many have happened since then, once each. */
    int countSince(Instant when);

    void markAllAsSeen();

    void forgetBefore(Instant when);
}
