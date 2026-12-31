package io.github.aldepe.taverna.identity.application;

import io.github.aldepe.taverna.identity.domain.Account;
import io.github.aldepe.taverna.identity.domain.AccountProblem;
import io.github.aldepe.taverna.identity.domain.EmailAddress;
import io.github.aldepe.taverna.shared.Logbook;
import io.github.aldepe.taverna.shared.Logbook.Happening;
import io.github.aldepe.taverna.shared.Logbook.Line;
import io.github.aldepe.taverna.shared.RefusedException;
import io.github.aldepe.taverna.shared.Secrets;
import io.github.aldepe.taverna.shared.UseCase;
import java.util.Optional;

@UseCase
public class SignIn {

    private final AccountRepositoryPort accounts;
    private final PasswordHasherPort passwords;
    private final String nobodysHash;
    private final Logbook logbook;

    public SignIn(AccountRepositoryPort accounts, PasswordHasherPort passwords, Logbook logbook) {
        this.accounts = accounts;
        this.passwords = passwords;
        this.nobodysHash = passwords.hash(Secrets.random());
        this.logbook = logbook;
    }

    /** It takes as long when the account does not exist, so the time does not say which addresses have one. */
    public Account execute(EmailAddress email, String password) {
        var account = accounts.find(email);
        var hash = account.map(Account::id).flatMap(accounts::passwordHashOf).orElse(nobodysHash);
        if (!passwords.matches(password, hash) || account.isEmpty()) {
            var who = account.map(Account::id);
            logbook.write(new Line(Happening.WRONG_PASSWORD, who, Optional.empty(), Optional.empty(), ""));
            throw new RefusedException(AccountProblem.WRONG_CREDENTIALS);
        }
        logbook.write(Line.of(Happening.SIGNED_IN, account.get().id()));
        return account.get();
    }
}
