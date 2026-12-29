package io.github.aldepe.taverna.identity.application;

import io.github.aldepe.taverna.identity.domain.AccountProblem;
import io.github.aldepe.taverna.identity.domain.EmailAddress;
import io.github.aldepe.taverna.identity.domain.EmailLink;
import io.github.aldepe.taverna.identity.domain.EmailLink.Purpose;
import io.github.aldepe.taverna.shared.RefusedException;
import io.github.aldepe.taverna.shared.Secrets;
import java.time.Clock;

/** What every use case that sends or opens a link does in the same way. */
final class EmailLinks {

    private final EmailLinkRepositoryPort links;
    private final Clock clock;

    EmailLinks(EmailLinkRepositoryPort links, Clock clock) {
        this.links = links;
        this.clock = clock;
    }

    /** Gives back the secret, which from then on only exists in the message. */
    String create(Purpose purpose, EmailAddress email) {
        var now = clock.instant();
        links.deleteExpired(now);
        var secret = Secrets.random();
        links.add(Secrets.hash(secret), EmailLink.sentAt(now, purpose, email));
        return secret;
    }

    EmailLink read(String secret) {
        return links.find(Secrets.hash(secret))
                .filter(link -> link.worksAt(clock.instant()))
                .orElseThrow(() -> new RefusedException(AccountProblem.LINK_NOT_VALID));
    }

    EmailLink read(String secret, Purpose purpose) {
        var link = read(secret);
        if (link.purpose() != purpose) {
            throw new RefusedException(AccountProblem.LINK_NOT_VALID);
        }
        return link;
    }

    void use(String secret, EmailLink link) {
        if (!links.use(Secrets.hash(secret))) {
            throw new RefusedException(AccountProblem.LINK_NOT_VALID);
        }
        links.deleteLike(link);
    }
}
