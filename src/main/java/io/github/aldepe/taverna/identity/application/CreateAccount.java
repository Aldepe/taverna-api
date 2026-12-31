package io.github.aldepe.taverna.identity.application;

import io.github.aldepe.taverna.identity.InvitationCheck;
import io.github.aldepe.taverna.identity.domain.Account;
import io.github.aldepe.taverna.identity.domain.EmailLink.Purpose;
import io.github.aldepe.taverna.identity.domain.PasswordRules;
import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.Logbook;
import io.github.aldepe.taverna.shared.Logbook.Happening;
import io.github.aldepe.taverna.shared.Logbook.Line;
import io.github.aldepe.taverna.shared.UseCase;
import java.time.Clock;

/**
 * The second half of creating an account: the link has been opened, so the address is real. The first one is for whoever
 * has Taverna in their PC, who looks after it from then on.
 */
@UseCase
public class CreateAccount {

    private final AccountRepositoryPort accounts;
    private final Admission admission;
    private final EmailLinks links;
    private final PasswordHasherPort passwords;
    private final Clock clock;
    private final Logbook logbook;

    public CreateAccount(
            AccountRepositoryPort accounts,
            InvitationCheck invitations,
            EmailLinkRepositoryPort links,
            PasswordHasherPort passwords,
            Clock clock,
            Logbook logbook) {
        this.accounts = accounts;
        this.admission = new Admission(accounts, invitations);
        this.links = new EmailLinks(links, clock);
        this.passwords = passwords;
        this.clock = clock;
        this.logbook = logbook;
    }

    public Account execute(String secret, String invitation, String name, String password) {
        var link = links.read(secret, Purpose.CREATE_ACCOUNT);
        var account = new Account(AccountId.random(), link.email(), name, clock.instant(), false);
        PasswordRules.check(password, account.email(), account.name());
        if (admission.checkBeforeCreating(invitation)) {
            account = account.asKeeper();
        }
        links.use(secret, link);
        accounts.add(account, passwords.hash(password));
        logbook.write(Line.of(Happening.ACCOUNT_CREATED, account.id()));
        return account;
    }
}
