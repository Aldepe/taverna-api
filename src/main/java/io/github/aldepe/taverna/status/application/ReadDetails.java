package io.github.aldepe.taverna.status.application;

import io.github.aldepe.taverna.identity.AccountDirectory;
import io.github.aldepe.taverna.identity.Keeper;
import io.github.aldepe.taverna.live.WhoIsHere;
import io.github.aldepe.taverna.live.WhoIsHere.Visitor;
import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.UseCase;
import io.github.aldepe.taverna.status.domain.Fall;
import io.github.aldepe.taverna.status.domain.Gauges;
import io.github.aldepe.taverna.status.domain.Outside;
import io.github.aldepe.taverna.status.domain.Pulse;
import java.time.Clock;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** How everything is going. Only for whoever looks after Taverna. */
@UseCase
public class ReadDetails {

    private static final Duration A_DAY = Duration.ofDays(1);

    private final Keeper keeper;
    private final GaugesPort gauges;
    private final PulseRepositoryPort pulses;
    private final ServerStartRepositoryPort starts;
    private final Optional<OutsidePort> outside;
    private final WhoIsHere people;
    private final AccountDirectory accounts;
    private final Clock clock;

    public ReadDetails(
            Keeper keeper,
            GaugesPort gauges,
            PulseRepositoryPort pulses,
            ServerStartRepositoryPort starts,
            Optional<OutsidePort> outside,
            WhoIsHere people,
            AccountDirectory accounts,
            Clock clock) {
        this.keeper = keeper;
        this.gauges = gauges;
        this.pulses = pulses;
        this.starts = starts;
        this.outside = outside;
        this.people = people;
        this.accounts = accounts;
        this.clock = clock;
    }

    /**
     * @param falls the ones of the last month, the newest first
     * @param outside empty when it is not open to the Internet
     */
    public record Details(
            Gauges now,
            List<Pulse> lastDay,
            List<Visitor> people,
            Map<AccountId, String> names,
            List<Fall> falls,
            Optional<Outside> outside) {}

    public Details execute(AccountId who) {
        keeper.check(who);
        var now = clock.instant();
        var here = people.everywhere();
        return new Details(
                gauges.read(),
                pulses.since(now.minus(A_DAY)),
                here,
                accounts.namesOf(here.stream().map(Visitor::account).distinct().toList()),
                starts.fallsSince(now.minus(Pulse.KEPT)),
                outside.flatMap(OutsidePort::last));
    }
}
