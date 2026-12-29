package io.github.aldepe.taverna.identity;

import java.util.UUID;

/** For the modules that keep something open for a session. When it ends, that has to end too. */
public interface SessionEnd {
    void ended(UUID session);
}
