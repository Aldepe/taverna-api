package io.github.aldepe.taverna.status.application;

import io.github.aldepe.taverna.status.domain.Outside;
import java.util.Optional;

/** The door to the Internet. There is none when Taverna is only for this PC or its network. */
public interface OutsidePort {

    /** Goes out and comes back, which can take some seconds. */
    void tryIt();

    /** How it went the last time. */
    Optional<Outside> last();
}
