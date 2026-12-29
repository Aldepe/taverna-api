package io.github.aldepe.taverna.identity.infrastructure.persistence;

import io.github.aldepe.taverna.identity.AccountDirectory;
import io.github.aldepe.taverna.identity.application.AccountRepositoryPort;
import io.github.aldepe.taverna.identity.domain.Account;
import io.github.aldepe.taverna.identity.domain.AccountProblem;
import io.github.aldepe.taverna.identity.domain.EmailAddress;
import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.RefusedException;
import jakarta.persistence.EntityManager;
import java.util.Collection;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;
import org.hibernate.exception.ConstraintViolationException;
import org.springframework.stereotype.Repository;

@Repository
class JpaAccountRepository implements AccountRepositoryPort, AccountDirectory {

    private final AccountJpaRepository accounts;
    private final EntityManager entities;

    JpaAccountRepository(AccountJpaRepository accounts, EntityManager entities) {
        this.accounts = accounts;
        this.entities = entities;
    }

    @Override
    public boolean isEmpty() {
        return accounts.count() == 0;
    }

    @Override
    public boolean isEmptyAndStaysSo() {
        if (!isEmpty()) {
            return false;
        }
        accounts.lockTable();
        return isEmpty();
    }

    @Override
    public Optional<Account> find(AccountId id) {
        return accounts.findById(id.value()).map(AccountEntity::toAccount);
    }

    @Override
    public Optional<Account> find(EmailAddress email) {
        return accounts.findByEmail(email.value()).map(AccountEntity::toAccount);
    }

    @Override
    public void add(Account account, String passwordHash) {
        try {
            entities.persist(new AccountEntity(account, passwordHash));
            // Now, and not at the end of the transaction, to be able to say what was wrong.
            entities.flush();
        } catch (ConstraintViolationException taken) {
            throw new RefusedException(AccountProblem.EMAIL_TAKEN, taken);
        }
    }

    @Override
    public void rename(AccountId id, String name) {
        accounts.rename(id.value(), name);
    }

    @Override
    public Optional<String> passwordHashOf(AccountId id) {
        return accounts.findPasswordHash(id.value());
    }

    @Override
    public void changePasswordHash(AccountId id, String passwordHash) {
        accounts.changePasswordHash(id.value(), passwordHash);
    }

    @Override
    public void delete(AccountId id) {
        accounts.deleteDirectly(id.value());
    }

    @Override
    public Map<AccountId, String> namesOf(Collection<AccountId> ids) {
        return accounts.findNames(ids.stream().map(AccountId::value).toList()).stream()
                .collect(Collectors.toMap(row -> new AccountId(row.getId()), AccountJpaRepository.Name::getName));
    }
}
