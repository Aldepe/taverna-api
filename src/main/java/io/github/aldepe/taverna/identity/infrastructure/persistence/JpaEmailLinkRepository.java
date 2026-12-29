package io.github.aldepe.taverna.identity.infrastructure.persistence;

import io.github.aldepe.taverna.identity.application.EmailLinkRepositoryPort;
import io.github.aldepe.taverna.identity.domain.EmailLink;
import jakarta.persistence.EntityManager;
import java.time.Instant;
import java.util.Optional;
import org.springframework.stereotype.Repository;

@Repository
class JpaEmailLinkRepository implements EmailLinkRepositoryPort {

    private final EmailLinkJpaRepository links;
    private final EntityManager entities;

    JpaEmailLinkRepository(EmailLinkJpaRepository links, EntityManager entities) {
        this.links = links;
        this.entities = entities;
    }

    @Override
    public void add(String secretHash, EmailLink link) {
        entities.persist(new EmailLinkEntity(secretHash, link));
    }

    @Override
    public Optional<EmailLink> find(String secretHash) {
        return links.findById(secretHash).map(EmailLinkEntity::toLink);
    }

    @Override
    public boolean use(String secretHash) {
        return links.deleteBySecretHash(secretHash) == 1;
    }

    @Override
    public void deleteLike(EmailLink link) {
        links.deleteLike(link.purpose(), link.email().value());
    }

    @Override
    public void deleteExpired(Instant now) {
        links.deleteExpired(now);
    }
}
