package io.github.aldepe.taverna.status.infrastructure.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;

@Entity
@Table(name = "server_start")
class ServerStartEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "started_at", nullable = false, updatable = false)
    private Instant startedAt;

    @Column(name = "last_seen_at")
    private Instant lastSeenAt;

    @Column(name = "stopped_at")
    private Instant stoppedAt;

    /** For Hibernate. */
    protected ServerStartEntity() {}

    ServerStartEntity(Instant startedAt) {
        this.startedAt = startedAt;
        this.lastSeenAt = startedAt;
    }
}
