package io.github.aldepe.taverna.status.infrastructure.persistence;

import java.time.Instant;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

interface ServerStartJpaRepository extends JpaRepository<ServerStartEntity, Long> {

    @Query("select count(s) as starts, min(s.startedAt) as firstStart, max(s.startedAt) as lastStart"
            + " from ServerStartEntity s")
    Totals totals();

    @Modifying
    @Query("update ServerStartEntity s set s.lastSeenAt = :when"
            + " where s.id = (select max(l.id) from ServerStartEntity l)")
    void seen(Instant when);

    @Modifying
    @Query("update ServerStartEntity s set s.lastSeenAt = :when, s.stoppedAt = :when"
            + " where s.id = (select max(l.id) from ServerStartEntity l)")
    void stopped(Instant when);

    /** The versions before this did not leave any sign, so nothing can be said about them. */
    @Query("select s.lastSeenAt as at, min(n.startedAt) as backAt from ServerStartEntity s, ServerStartEntity n"
            + " where n.id > s.id and s.stoppedAt is null and s.lastSeenAt >= :when"
            + " group by s.id, s.lastSeenAt order by s.lastSeenAt desc")
    List<FallRow> falls(Instant when);

    interface FallRow {

        Instant getAt();

        Instant getBackAt();
    }

    interface Totals {

        long getStarts();

        Instant getFirstStart();

        Instant getLastStart();
    }
}
