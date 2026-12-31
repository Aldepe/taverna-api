package io.github.aldepe.taverna.status.application;

import io.github.aldepe.taverna.live.WhoIsHere;
import io.github.aldepe.taverna.live.WhoIsHere.Visitor;
import io.github.aldepe.taverna.shared.UseCase;
import io.github.aldepe.taverna.status.Watcher;
import io.github.aldepe.taverna.status.domain.Pulse;
import java.time.Clock;
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;

/** Writes down how Taverna is going now, so that a slow evening can be looked at the day after. */
@UseCase
public class TakePulse {

    private final GaugesPort gauges;
    private final PulseRepositoryPort pulses;
    private final WhoIsHere people;
    private final List<Watcher> watchers;
    private final Clock clock;
    private final AtomicLong messagesBefore = new AtomicLong();

    public TakePulse(
            GaugesPort gauges, PulseRepositoryPort pulses, WhoIsHere people, List<Watcher> watchers, Clock clock) {
        this.gauges = gauges;
        this.pulses = pulses;
        this.people = people;
        this.watchers = List.copyOf(watchers);
        this.clock = clock;
    }

    public void execute() {
        var now = clock.instant();
        var before = now.minus(Pulse.EVERY);
        var read = gauges.read();
        var messages = read.messages() - messagesBefore.getAndSet(read.messages());
        var failures =
                watchers.stream().mapToInt(it -> it.failuresSince(before)).sum();
        pulses.forgetBefore(now.minus(Pulse.KEPT));
        pulses.add(new Pulse(
                now,
                read.speed(),
                (int) people.everywhere().stream()
                        .map(Visitor::account)
                        .distinct()
                        .count(),
                (int) messages,
                failures,
                read.processor(),
                read.memory(),
                read.database()));
    }
}
