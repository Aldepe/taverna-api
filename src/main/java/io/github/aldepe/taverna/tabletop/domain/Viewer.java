package io.github.aldepe.taverna.tabletop.domain;

import io.github.aldepe.taverna.shared.AccountId;
import java.util.Objects;

/** Somebody in front of the table. What they see and what they can touch depends on this and on nothing else. */
public record Viewer(AccountId account, boolean dm) {

    public Viewer {
        Objects.requireNonNull(account, "account");
    }
}
