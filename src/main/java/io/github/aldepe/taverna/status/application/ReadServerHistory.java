package io.github.aldepe.taverna.status.application;

import io.github.aldepe.taverna.shared.UseCase;
import io.github.aldepe.taverna.status.domain.ServerHistory;
import java.util.Optional;

@UseCase
public class ReadServerHistory {

    private final ServerStartRepositoryPort starts;

    public ReadServerHistory(ServerStartRepositoryPort starts) {
        this.starts = starts;
    }

    public Optional<ServerHistory> execute() {
        return starts.history();
    }
}
