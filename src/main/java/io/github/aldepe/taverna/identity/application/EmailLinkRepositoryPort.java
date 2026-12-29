package io.github.aldepe.taverna.identity.application;

import io.github.aldepe.taverna.identity.domain.EmailLink;
import java.time.Instant;
import java.util.Optional;

/** The links are found by the hash of their secret, because the secret itself is not saved. */
public interface EmailLinkRepositoryPort {

    void add(String secretHash, EmailLink link);

    Optional<EmailLink> find(String secretHash);

    /** Only one call can use a link, even if several arrive at the same time. The others get false. */
    boolean use(String secretHash);

    /** The other links that were sent to the same address for the same thing. */
    void deleteLike(EmailLink link);

    void deleteExpired(Instant now);
}
