package io.github.aldepe.taverna.copies.application;

import io.github.aldepe.taverna.shared.UseCase;
import io.github.aldepe.taverna.status.Trouble;
import io.github.aldepe.taverna.status.Watcher;
import java.util.Set;

@UseCase
public class WatchCopies implements Watcher {

    private final CopyRounds rounds;

    public WatchCopies(CopyRounds rounds) {
        this.rounds = rounds;
    }

    @Override
    public Set<Trouble> troubles() {
        return rounds.isMissingOne() ? Set.of(Trouble.NO_COPY) : Set.of();
    }
}
