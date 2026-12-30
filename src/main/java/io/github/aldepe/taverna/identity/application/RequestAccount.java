package io.github.aldepe.taverna.identity.application;

import io.github.aldepe.taverna.identity.InvitationCheck;
import io.github.aldepe.taverna.identity.domain.AccountProblem;
import io.github.aldepe.taverna.identity.domain.EmailAddress;
import io.github.aldepe.taverna.identity.domain.EmailLink.Purpose;
import io.github.aldepe.taverna.shared.RefusedException;
import io.github.aldepe.taverna.shared.UseCase;
import java.time.Clock;
import java.util.Optional;

/** The first half of creating an account: the message with the link. */
@UseCase
public class RequestAccount {

    private final AccountRepositoryPort accounts;
    private final Admission admission;
    private final EmailLinks links;
    private final Optional<AccountMailPort> mail;

    public RequestAccount(
            AccountRepositoryPort accounts,
            InvitationCheck invitations,
            EmailLinkRepositoryPort links,
            Optional<AccountMailPort> mail,
            Clock clock) {
        this.accounts = accounts;
        this.admission = new Admission(accounts, invitations);
        this.links = new EmailLinks(links, clock);
        this.mail = mail;
    }

    /**
     * It ends the same way when the address already has an account. Only its owner finds out, in the message. If Taverna
     * does not send any, whoever asks gets what would have been in it: their invitation is enough.
     */
    public Optional<String> execute(EmailAddress email, String invitation, boolean isNear) {
        var accepted = admission.check(invitation, isNear);
        var isTaken = accounts.find(email).isPresent();
        if (mail.isEmpty()) {
            if (isTaken) {
                throw new RefusedException(AccountProblem.EMAIL_TAKEN);
            }
            return Optional.of(links.create(Purpose.CREATE_ACCOUNT, email));
        }
        if (isTaken) {
            mail.get().sayThereIsAnAccountAlready(email, accepted);
        } else {
            mail.get().sendLinkToCreateAccount(email, links.create(Purpose.CREATE_ACCOUNT, email), accepted);
        }
        return Optional.empty();
    }
}
