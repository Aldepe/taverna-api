package io.github.aldepe.taverna.identity.infrastructure.persistence;

import io.github.aldepe.taverna.identity.domain.EmailAddress;
import io.github.aldepe.taverna.identity.domain.EmailLink;
import io.github.aldepe.taverna.identity.domain.EmailLink.Purpose;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;

@Entity
@Table(name = "email_link")
class EmailLinkEntity {

    @Id
    @Column(name = "secret_hash")
    private String secretHash;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, updatable = false)
    private Purpose purpose;

    @Column(nullable = false, updatable = false)
    private String email;

    @Column(name = "expires_at", nullable = false, updatable = false)
    private Instant expiresAt;

    /** For Hibernate. */
    protected EmailLinkEntity() {}

    EmailLinkEntity(String secretHash, EmailLink link) {
        this.secretHash = secretHash;
        this.purpose = link.purpose();
        this.email = link.email().value();
        this.expiresAt = link.expiresAt();
    }

    EmailLink toLink() {
        return new EmailLink(purpose, new EmailAddress(email), expiresAt);
    }
}
