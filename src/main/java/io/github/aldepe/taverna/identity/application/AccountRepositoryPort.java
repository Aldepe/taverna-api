package io.github.aldepe.taverna.identity.application;

import io.github.aldepe.taverna.identity.domain.Account;
import io.github.aldepe.taverna.identity.domain.EmailAddress;
import io.github.aldepe.taverna.shared.AccountId;
import java.util.Optional;

public interface AccountRepositoryPort {

    boolean isEmpty();

    /** Like {@link #isEmpty()}, but nobody else can create an account until this use case ends. */
    boolean isEmptyAndStaysSo();

    Optional<Account> find(AccountId id);

    Optional<Account> find(EmailAddress email);

    /** Refuses an address that already has an account. */
    void add(Account account, String passwordHash);

    void rename(AccountId id, String name);

    Optional<String> passwordHashOf(AccountId id);

    void changePasswordHash(AccountId id, String passwordHash);

    void delete(AccountId id);
}
