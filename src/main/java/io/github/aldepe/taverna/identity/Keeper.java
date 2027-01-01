package io.github.aldepe.taverna.identity;

import io.github.aldepe.taverna.shared.AccountId;

/** Whoever looks after Taverna, because it is in their PC. There is one at most. */
public interface Keeper {

    boolean is(AccountId account);

    /** For what nobody else can see or do. */
    void check(AccountId account);
}
