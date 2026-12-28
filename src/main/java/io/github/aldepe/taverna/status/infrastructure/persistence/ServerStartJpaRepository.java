package io.github.aldepe.taverna.status.infrastructure.persistence;

import java.time.Instant;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

interface ServerStartJpaRepository extends JpaRepository<ServerStartEntity, Long> {

    @Query("select count(s) as starts, min(s.startedAt) as firstStart, max(s.startedAt) as lastStart"
            + " from ServerStartEntity s")
    Totals totals();

    interface Totals {

        long getStarts();

        Instant getFirstStart();

        Instant getLastStart();
    }
}
