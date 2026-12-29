package io.github.aldepe.taverna.identity.application;

import io.github.aldepe.taverna.identity.domain.EmailAddress;
import io.github.aldepe.taverna.identity.domain.EmailLink.Purpose;
import io.github.aldepe.taverna.shared.UseCase;
import java.time.Clock;

/** Sends a link to whoever has forgotten the password. An address without an account gets nothing. */
@UseCase
public class RequestPasswordReset {

    private final AccountRepositoryPort accounts;
    private final EmailLinks links;
    private final AccountMailPort mail;

    public RequestPasswordReset(
            AccountRepositoryPort accounts, EmailLinkRepositoryPort links, AccountMailPort mail, Clock clock) {
        this.accounts = accounts;
        this.links = new EmailLinks(links, clock);
        this.mail = mail;
    }

    public void execute(EmailAddress email) {
        if (accounts.find(email).isPresent()) {
            mail.sendLinkToResetPassword(email, links.create(Purpose.RESET_PASSWORD, email));
        }
    }
}
