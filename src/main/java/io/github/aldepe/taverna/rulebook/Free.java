package io.github.aldepe.taverna.rulebook;

import java.util.Objects;
import java.util.Optional;

/** A spell that somebody can cast without spending a slot: as many times as they want, or only some. */
public record Free(Optional<Amount> amount, Rest comeback) {

    public static final Free AT_WILL = new Free(Optional.empty(), Rest.LONG);

    public Free {
        Objects.requireNonNull(amount, "amount");
        Objects.requireNonNull(comeback, "comeback");
    }

    public boolean isAtWill() {
        return amount.isEmpty();
    }
}
