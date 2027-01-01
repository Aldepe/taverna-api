package io.github.aldepe.taverna.status.application;

import io.github.aldepe.taverna.identity.Keeper;
import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.UseCase;
import io.github.aldepe.taverna.status.Trouble;
import io.github.aldepe.taverna.status.Watcher;
import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/** What has to be looked at now. Most of it is known by other modules. */
@UseCase
public class ReadTroubles {

    private final Keeper keeper;
    private final GaugesPort gauges;
    private final Optional<OutsidePort> outside;
    private final List<Watcher> watchers;

    public ReadTroubles(Keeper keeper, GaugesPort gauges, Optional<OutsidePort> outside, List<Watcher> watchers) {
        this.keeper = keeper;
        this.gauges = gauges;
        this.outside = outside;
        this.watchers = List.copyOf(watchers);
    }

    /** Only for whoever looks after Taverna. */
    public Set<Trouble> execute(AccountId who) {
        keeper.check(who);
        return execute();
    }

    public Set<Trouble> execute() {
        var troubles = EnumSet.noneOf(Trouble.class);
        watchers.forEach(watcher -> troubles.addAll(watcher.troubles()));
        if (gauges.read().isRunningOutOfDisk()) {
            troubles.add(Trouble.LITTLE_DISK);
        }
        if (outside.flatMap(OutsidePort::last).filter(it -> !it.isOpen()).isPresent()) {
            troubles.add(Trouble.NOT_FROM_OUTSIDE);
        }
        return troubles;
    }
}
