package io.github.aldepe.taverna.identity.application;

import io.github.aldepe.taverna.identity.domain.EmailLink;
import io.github.aldepe.taverna.shared.UseCase;
import java.time.Clock;

/** What a link is for, without using it. */
@UseCase
public class ReadEmailLink {

    private final EmailLinks links;

    public ReadEmailLink(EmailLinkRepositoryPort links, Clock clock) {
        this.links = new EmailLinks(links, clock);
    }

    public EmailLink execute(String secret) {
        return links.read(secret);
    }
}
