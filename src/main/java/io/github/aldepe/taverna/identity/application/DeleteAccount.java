package io.github.aldepe.taverna.identity.application;

import io.github.aldepe.taverna.identity.AccountRemoval;
import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.Logbook;
import io.github.aldepe.taverna.shared.Logbook.Happening;
import io.github.aldepe.taverna.shared.Logbook.Line;
import io.github.aldepe.taverna.shared.UseCase;
import java.util.List;

@UseCase
public class DeleteAccount {

    private final AccountRepositoryPort accounts;
    private final OpenSessionsPort sessions;
    private final OwnPassword ownPassword;
    private final List<AccountRemoval> others;
    private final Logbook logbook;

    public DeleteAccount(
            AccountRepositoryPort accounts,
            PasswordHasherPort passwords,
            OpenSessionsPort sessions,
            List<AccountRemoval> others,
            Logbook logbook) {
        this.accounts = accounts;
        this.sessions = sessions;
        this.ownPassword = new OwnPassword(accounts, passwords);
        this.others = List.copyOf(others);
        this.logbook = logbook;
    }

    public void execute(AccountId id, String password) {
        ownPassword.check(id, password);
        others.forEach(module -> module.beforeDeleting(id));
        // Before, because afterwards nobody knows what they were called.
        logbook.write(Line.of(Happening.ACCOUNT_DELETED, id));
        accounts.delete(id);
        sessions.closeAll(id);
    }
}
