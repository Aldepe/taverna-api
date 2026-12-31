package io.github.aldepe.taverna.status.application;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.aldepe.taverna.status.domain.Fall;
import io.github.aldepe.taverna.status.domain.ServerHistory;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class RecordServerStartTest {

    private static final Instant NOW = Instant.parse("2026-12-28T18:00:00Z");

    @Test
    void savesTheTimeOfTheStart() {
        var saved = new ArrayList<Instant>();

        new RecordServerStart(new InMemoryStarts(saved), Clock.fixed(NOW, ZoneOffset.UTC)).execute();

        assertThat(saved).containsExactly(NOW);
    }

    private record InMemoryStarts(List<Instant> saved) implements ServerStartRepositoryPort {

        @Override
        public void add(Instant startedAt) {
            saved.add(startedAt);
        }

        @Override
        public Optional<ServerHistory> history() {
            return Optional.empty();
        }

        @Override
        public void seen(Instant when) {}

        @Override
        public void stopped(Instant when) {}

        @Override
        public List<Fall> fallsSince(Instant when) {
            return List.of();
        }
    }
}
