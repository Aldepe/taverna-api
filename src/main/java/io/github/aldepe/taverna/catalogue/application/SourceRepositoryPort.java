package io.github.aldepe.taverna.catalogue.application;

import io.github.aldepe.taverna.catalogue.domain.EntrySource;
import io.github.aldepe.taverna.catalogue.domain.SourceState;
import java.util.List;
import java.util.Optional;

public interface SourceRepositoryPort {

    List<SourceState> all();

    Optional<SourceState> find(EntrySource source);

    void save(SourceState state);
}
