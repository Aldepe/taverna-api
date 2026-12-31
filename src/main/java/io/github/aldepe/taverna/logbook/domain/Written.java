package io.github.aldepe.taverna.logbook.domain;

import io.github.aldepe.taverna.shared.Deletable;
import io.github.aldepe.taverna.shared.Logbook.Happening;
import java.time.Instant;
import java.util.Optional;

/**
 * Something that is written in the log.
 *
 * @param who their name, or nothing when nobody knew them
 * @param about what it was called. It is empty when whoever reads it should not know it
 * @param fromOutside whether they came from the Internet, and not from this PC or its network
 * @param browser what their browser said about itself
 */
public record Written(
        long id,
        Happening what,
        String who,
        String campaign,
        Optional<Deletable> kind,
        Optional<String> about,
        boolean fromOutside,
        String browser,
        Instant at,
        Instant lastAt,
        int times) {}
