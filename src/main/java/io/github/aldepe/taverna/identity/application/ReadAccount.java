package io.github.aldepe.taverna.identity.application;

import io.github.aldepe.taverna.identity.domain.Account;
import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.UseCase;
import java.util.Optional;

@UseCase
public class ReadAccount {

    private final AccountRepositoryPort accounts;

    public ReadAccount(AccountRepositoryPort accounts) {
        this.accounts = accounts;
    }

    public Optional<Account> execute(AccountId id) {
        return accounts.find(id);
    }
}
