package io.github.aldepe.taverna.identity.application;

import io.github.aldepe.taverna.identity.domain.Account;
import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.UseCase;

@UseCase
public class ChangeName {

    private final AccountRepositoryPort accounts;

    public ChangeName(AccountRepositoryPort accounts) {
        this.accounts = accounts;
    }

    public Account execute(AccountId id, String name) {
        var account = accounts.find(id).orElseThrow().withName(name);
        accounts.rename(id, account.name());
        return account;
    }
}
