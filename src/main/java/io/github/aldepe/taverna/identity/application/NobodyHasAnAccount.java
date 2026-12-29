package io.github.aldepe.taverna.identity.application;

import io.github.aldepe.taverna.shared.UseCase;

/** Whether Taverna is new, and the next person can create an account without an invitation. */
@UseCase
public class NobodyHasAnAccount {

    private final AccountRepositoryPort accounts;

    public NobodyHasAnAccount(AccountRepositoryPort accounts) {
        this.accounts = accounts;
    }

    public boolean execute() {
        return accounts.isEmpty();
    }
}
