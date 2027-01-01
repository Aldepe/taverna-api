package io.github.aldepe.taverna.identity.infrastructure.persistence;

import io.github.aldepe.taverna.identity.domain.Account;
import io.github.aldepe.taverna.identity.domain.EmailAddress;
import io.github.aldepe.taverna.shared.AccountId;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "account")
class AccountEntity {

    @Id
    private UUID id;

    @Column(nullable = false, updatable = false)
    private String email;

    @Column(nullable = false)
    private String name;

    @Column(name = "password_hash", nullable = false)
    private String passwordHash;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(nullable = false, updatable = false)
    private boolean keeper;

    /** For Hibernate. */
    protected AccountEntity() {}

    AccountEntity(Account account, String passwordHash) {
        this.id = account.id().value();
        this.email = account.email().value();
        this.name = account.name();
        this.passwordHash = passwordHash;
        this.createdAt = account.createdAt();
        this.keeper = account.keeper();
    }

    Account toAccount() {
        return new Account(new AccountId(id), new EmailAddress(email), name, createdAt, keeper);
    }
}
