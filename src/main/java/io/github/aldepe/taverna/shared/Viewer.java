package io.github.aldepe.taverna.shared;

import java.util.Objects;

/** Somebody who is looking at a campaign. What they see and what they can touch depends on this and on nothing else. */
public record Viewer(AccountId account, boolean dm) {

    public Viewer {
        Objects.requireNonNull(account, "account");
    }
}
