package io.github.aldepe.taverna.identity.application;

import io.github.aldepe.taverna.identity.domain.PasswordRules;
import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.Logbook;
import io.github.aldepe.taverna.shared.Logbook.Happening;
import io.github.aldepe.taverna.shared.Logbook.Line;
import io.github.aldepe.taverna.shared.UseCase;
import java.util.UUID;

/** Changes the password and closes every session but the one that is asking. */
@UseCase
public class ChangePassword {

    private final AccountRepositoryPort accounts;
    private final PasswordHasherPort passwords;
    private final OpenSessionsPort sessions;
    private final OwnPassword ownPassword;
    private final Logbook logbook;

    public ChangePassword(
            AccountRepositoryPort accounts, PasswordHasherPort passwords, OpenSessionsPort sessions, Logbook logbook) {
        this.accounts = accounts;
        this.passwords = passwords;
        this.sessions = sessions;
        this.ownPassword = new OwnPassword(accounts, passwords);
        this.logbook = logbook;
    }

    public void execute(AccountId id, UUID currentSession, String currentPassword, String newPassword) {
        ownPassword.check(id, currentPassword);
        var account = accounts.find(id).orElseThrow();
        PasswordRules.check(newPassword, account.email(), account.name());
        accounts.changePasswordHash(id, passwords.hash(newPassword));
        sessions.closeAllExcept(id, currentSession);
        logbook.write(Line.of(Happening.PASSWORD_CHANGED, id));
    }
}
