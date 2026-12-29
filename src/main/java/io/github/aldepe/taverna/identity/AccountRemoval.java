package io.github.aldepe.taverna.identity;

import io.github.aldepe.taverna.shared.AccountId;

/** For the modules that keep something of an account. They are told before it is deleted. */
public interface AccountRemoval {

    /** Forgets the account, or refuses when something would be left without an owner. */
    void beforeDeleting(AccountId account);
}
