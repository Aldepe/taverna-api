package io.github.aldepe.taverna.identity.application;

import io.github.aldepe.taverna.identity.Keeper;
import io.github.aldepe.taverna.identity.domain.Account;
import io.github.aldepe.taverna.identity.domain.AccountProblem;
import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.RefusedException;
import io.github.aldepe.taverna.shared.UseCase;

@UseCase
public class FindKeeper implements Keeper {

    private final AccountRepositoryPort accounts;

    public FindKeeper(AccountRepositoryPort accounts) {
        this.accounts = accounts;
    }

    @Override
    public boolean is(AccountId account) {
        return accounts.find(account).filter(Account::keeper).isPresent();
    }

    @Override
    public void check(AccountId account) {
        if (!is(account)) {
            throw new RefusedException(AccountProblem.ONLY_THE_KEEPER);
        }
    }
}
