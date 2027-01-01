package io.github.aldepe.taverna.failures.application;

import io.github.aldepe.taverna.failures.domain.Failure;
import io.github.aldepe.taverna.identity.AccountDirectory;
import io.github.aldepe.taverna.identity.Keeper;
import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.UseCase;
import java.util.List;
import java.util.Map;

/** What has failed in the last month. Only for whoever looks after Taverna. */
@UseCase
public class ReadFailures {

    private static final int MOST = 100;

    private final Keeper keeper;
    private final FailureRepositoryPort failures;
    private final AccountDirectory accounts;

    public ReadFailures(Keeper keeper, FailureRepositoryPort failures, AccountDirectory accounts) {
        this.keeper = keeper;
        this.failures = failures;
        this.accounts = accounts;
    }

    /** With the names of whoever they happened to. */
    public record Found(List<Failure> failures, Map<AccountId, String> names) {}

    public Found execute(AccountId who) {
        keeper.check(who);
        var last = failures.last(MOST);
        var people =
                last.stream().flatMap(it -> it.last().who().stream()).distinct().toList();
        return new Found(last, accounts.namesOf(people));
    }

    /** From here on, only what fails again asks to be looked at. */
    public void markAllAsSeen(AccountId who) {
        keeper.check(who);
        failures.markAllAsSeen();
    }
}
