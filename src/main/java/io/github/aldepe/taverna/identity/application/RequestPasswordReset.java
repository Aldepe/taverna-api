package io.github.aldepe.taverna.identity.application;

import io.github.aldepe.taverna.identity.domain.AccountProblem;
import io.github.aldepe.taverna.identity.domain.EmailAddress;
import io.github.aldepe.taverna.identity.domain.EmailLink.Purpose;
import io.github.aldepe.taverna.shared.RefusedException;
import io.github.aldepe.taverna.shared.UseCase;
import java.time.Clock;
import java.util.Optional;

/** Sends a link to whoever has forgotten the password. An address without an account gets nothing. */
@UseCase
public class RequestPasswordReset {

    private final AccountRepositoryPort accounts;
    private final EmailLinks links;
    private final Optional<AccountMailPort> mail;

    public RequestPasswordReset(
            AccountRepositoryPort accounts,
            EmailLinkRepositoryPort links,
            Optional<AccountMailPort> mail,
            Clock clock) {
        this.accounts = accounts;
        this.links = new EmailLinks(links, clock);
        this.mail = mail;
    }

    /** Without messages, whoever has Taverna in their PC makes the link there. */
    public void mustBePossible() {
        if (mail.isEmpty()) {
            throw new RefusedException(AccountProblem.WITHOUT_MAIL);
        }
    }

    public void execute(EmailAddress email) {
        mustBePossible();
        if (accounts.find(email).isPresent()) {
            mail.orElseThrow().sendLinkToResetPassword(email, links.create(Purpose.RESET_PASSWORD, email));
        }
    }
}
