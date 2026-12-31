package io.github.aldepe.taverna.platform;

import io.github.aldepe.taverna.shared.AccountId;
import java.util.Optional;

/** Where everything that nobody expected is written down. Another module keeps it. */
public interface FailureBook {

    /**
     * Never fails, because whoever calls is already in trouble.
     *
     * @param doing the request or the command, without what somebody has written in it
     * @return the code for whoever was doing it, so that they can say which failure it was
     */
    String write(String doing, Throwable error, Optional<AccountId> who);
}
