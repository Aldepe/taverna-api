package io.github.aldepe.taverna.status.infrastructure.persistence;

import io.github.aldepe.taverna.status.application.ServerStartRepositoryPort;
import io.github.aldepe.taverna.status.domain.Fall;
import io.github.aldepe.taverna.status.domain.ServerHistory;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Repository;

@Repository
class JpaServerStartRepository implements ServerStartRepositoryPort {

    private final ServerStartJpaRepository starts;

    JpaServerStartRepository(ServerStartJpaRepository starts) {
        this.starts = starts;
    }

    @Override
    public void add(Instant startedAt) {
        starts.save(new ServerStartEntity(startedAt));
    }

    @Override
    public void seen(Instant when) {
        starts.seen(when);
    }

    @Override
    public void stopped(Instant when) {
        starts.stopped(when);
    }

    @Override
    public List<Fall> fallsSince(Instant when) {
        return starts.falls(when).stream()
                .map(row -> new Fall(row.getAt(), row.getBackAt()))
                .toList();
    }

    @Override
    public Optional<ServerHistory> history() {
        var totals = starts.totals();
        return totals.getStarts() == 0
                ? Optional.empty()
                : Optional.of(new ServerHistory(totals.getStarts(), totals.getFirstStart(), totals.getLastStart()));
    }
}
