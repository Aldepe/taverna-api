package io.github.aldepe.taverna.identity.application;

import io.github.aldepe.taverna.identity.domain.AccountProblem;
import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.RefusedException;

/** Asks for the password again before something serious, in case the device is in other hands. */
final class OwnPassword {

    private final AccountRepositoryPort accounts;
    private final PasswordHasherPort passwords;

    OwnPassword(AccountRepositoryPort accounts, PasswordHasherPort passwords) {
        this.accounts = accounts;
        this.passwords = passwords;
    }

    void check(AccountId account, String password) {
        var right = accounts.passwordHashOf(account)
                .filter(hash -> passwords.matches(password, hash))
                .isPresent();
        if (!right) {
            throw new RefusedException(AccountProblem.WRONG_PASSWORD);
        }
    }
}
