package io.github.aldepe.taverna.status;

import java.time.Instant;
import java.util.Set;

/** For the modules that know when something needs to be looked at. */
public interface Watcher {

    Set<Trouble> troubles();

    /** How many different things have failed since then. */
    default int failuresSince(Instant when) {
        return 0;
    }
}
