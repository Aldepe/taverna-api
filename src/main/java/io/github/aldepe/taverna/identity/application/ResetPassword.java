package io.github.aldepe.taverna.identity.application;

import io.github.aldepe.taverna.identity.domain.AccountProblem;
import io.github.aldepe.taverna.identity.domain.EmailLink.Purpose;
import io.github.aldepe.taverna.identity.domain.PasswordRules;
import io.github.aldepe.taverna.shared.RefusedException;
import io.github.aldepe.taverna.shared.UseCase;
import java.time.Clock;

/** Changes the password with a link. Whoever knew the old one is out, so every session is closed. */
@UseCase
public class ResetPassword {

    private final AccountRepositoryPort accounts;
    private final EmailLinks links;
    private final PasswordHasherPort passwords;
    private final OpenSessionsPort sessions;

    public ResetPassword(
            AccountRepositoryPort accounts,
            EmailLinkRepositoryPort links,
            PasswordHasherPort passwords,
            OpenSessionsPort sessions,
            Clock clock) {
        this.accounts = accounts;
        this.links = new EmailLinks(links, clock);
        this.passwords = passwords;
        this.sessions = sessions;
    }

    public void execute(String secret, String newPassword) {
        var link = links.read(secret, Purpose.RESET_PASSWORD);
        var account =
                accounts.find(link.email()).orElseThrow(() -> new RefusedException(AccountProblem.LINK_NOT_VALID));
        PasswordRules.check(newPassword, account.email(), account.name());
        links.use(secret, link);
        accounts.changePasswordHash(account.id(), passwords.hash(newPassword));
        sessions.closeAll(account.id());
    }
}
