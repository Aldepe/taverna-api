package io.github.aldepe.taverna.identity.application;

import io.github.aldepe.taverna.identity.InvitationCheck;
import io.github.aldepe.taverna.identity.domain.Account;
import io.github.aldepe.taverna.identity.domain.EmailLink.Purpose;
import io.github.aldepe.taverna.identity.domain.PasswordRules;
import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.UseCase;
import java.time.Clock;

/** The second half of creating an account: the link has been opened, so the address is real. */
@UseCase
public class CreateAccount {

    private final AccountRepositoryPort accounts;
    private final Admission admission;
    private final EmailLinks links;
    private final PasswordHasherPort passwords;
    private final Clock clock;

    public CreateAccount(
            AccountRepositoryPort accounts,
            InvitationCheck invitations,
            EmailLinkRepositoryPort links,
            PasswordHasherPort passwords,
            Clock clock) {
        this.accounts = accounts;
        this.admission = new Admission(accounts, invitations);
        this.links = new EmailLinks(links, clock);
        this.passwords = passwords;
        this.clock = clock;
    }

    public Account execute(String secret, String invitation, String name, String password) {
        var link = links.read(secret, Purpose.CREATE_ACCOUNT);
        var account = new Account(AccountId.random(), link.email(), name, clock.instant());
        PasswordRules.check(password, account.email(), account.name());
        admission.checkBeforeCreating(invitation);
        links.use(secret, link);
        accounts.add(account, passwords.hash(password));
        return account;
    }
}
