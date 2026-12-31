package io.github.aldepe.taverna.tabletop.domain;

import io.github.aldepe.taverna.shared.AccountId;
import java.util.Set;

/** Which of the players can see what there is in a place: all of them, only some, or nobody. The DM always can. */
public record Witnesses(boolean everybody, Set<AccountId> some) {

    public static final Witnesses EVERYBODY = new Witnesses(true, Set.of());

    public Witnesses {
        some = everybody ? Set.of() : Set.copyOf(some);
    }

    public static Witnesses only(Set<AccountId> some) {
        return new Witnesses(false, some);
    }

    public boolean include(AccountId player) {
        return everybody || some.contains(player);
    }
}
