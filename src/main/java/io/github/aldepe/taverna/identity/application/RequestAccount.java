package io.github.aldepe.taverna.identity.application;

import io.github.aldepe.taverna.identity.InvitationCheck;
import io.github.aldepe.taverna.identity.domain.EmailAddress;
import io.github.aldepe.taverna.identity.domain.EmailLink.Purpose;
import io.github.aldepe.taverna.shared.UseCase;
import java.time.Clock;

/** The first half of creating an account: the message with the link. */
@UseCase
public class RequestAccount {

    private final AccountRepositoryPort accounts;
    private final Admission admission;
    private final EmailLinks links;
    private final AccountMailPort mail;

    public RequestAccount(
            AccountRepositoryPort accounts,
            InvitationCheck invitations,
            EmailLinkRepositoryPort links,
            AccountMailPort mail,
            Clock clock) {
        this.accounts = accounts;
        this.admission = new Admission(accounts, invitations);
        this.links = new EmailLinks(links, clock);
        this.mail = mail;
    }

    /** It ends the same way when the address already has an account. Only its owner finds out, in the message. */
    public void execute(EmailAddress email, String invitation, boolean isNear) {
        var accepted = admission.check(invitation, isNear);
        if (accounts.find(email).isPresent()) {
            mail.sayThereIsAnAccountAlready(email, accepted);
        } else {
            mail.sendLinkToCreateAccount(email, links.create(Purpose.CREATE_ACCOUNT, email), accepted);
        }
    }
}
