package io.github.aldepe.taverna.catalogue.domain;

import io.github.aldepe.taverna.shared.AccountId;
import java.util.Objects;

/**
 * Somebody who looks at the catalogue from a campaign. What its DM has written is there for all of them, except the
 * monsters.
 */
public record Reader(AccountId dm, boolean isTheDm) {

    public Reader {
        Objects.requireNonNull(dm, "dm");
    }

    boolean canKnowAbout(EntryKind kind) {
        return isTheDm || kind.isForThePlayers();
    }
}
