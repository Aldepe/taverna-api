package io.github.aldepe.taverna.identity.application;

import io.github.aldepe.taverna.identity.AccountRemoval;
import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.UseCase;
import java.util.List;

@UseCase
public class DeleteAccount {

    private final AccountRepositoryPort accounts;
    private final OpenSessionsPort sessions;
    private final OwnPassword ownPassword;
    private final List<AccountRemoval> others;

    public DeleteAccount(
            AccountRepositoryPort accounts,
            PasswordHasherPort passwords,
            OpenSessionsPort sessions,
            List<AccountRemoval> others) {
        this.accounts = accounts;
        this.sessions = sessions;
        this.ownPassword = new OwnPassword(accounts, passwords);
        this.others = List.copyOf(others);
    }

    public void execute(AccountId id, String password) {
        ownPassword.check(id, password);
        others.forEach(module -> module.beforeDeleting(id));
        accounts.delete(id);
        sessions.closeAll(id);
    }
}
