package io.github.aldepe.taverna.identity.infrastructure.persistence;

import io.github.aldepe.taverna.identity.domain.EmailLink.Purpose;
import java.time.Instant;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

interface EmailLinkJpaRepository extends JpaRepository<EmailLinkEntity, String> {

    @Modifying
    @Query("delete from EmailLinkEntity l where l.secretHash = :secretHash")
    int deleteBySecretHash(String secretHash);

    @Modifying
    @Query("delete from EmailLinkEntity l where l.purpose = :purpose and l.email = :email")
    void deleteLike(Purpose purpose, String email);

    @Modifying
    @Query("delete from EmailLinkEntity l where l.expiresAt <= :now")
    void deleteExpired(Instant now);
}
