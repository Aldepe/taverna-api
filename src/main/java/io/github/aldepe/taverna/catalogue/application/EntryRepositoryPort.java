package io.github.aldepe.taverna.catalogue.application;

import io.github.aldepe.taverna.catalogue.domain.Entry;
import io.github.aldepe.taverna.catalogue.domain.EntryKind;
import io.github.aldepe.taverna.catalogue.domain.Question;
import io.github.aldepe.taverna.catalogue.domain.Reader;
import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.EntryId;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

public interface EntryRepositoryPort {

    Optional<Entry> find(EntryId id);

    /** The ones that are there. */
    List<Entry> find(Collection<EntryId> ids);

    /**
     * What this person can see and is like that. The ones whose name begins with the words go first, and then the ones
     * that only have them somewhere. Without words, by their name.
     */
    List<Entry> look(Reader reader, Question question);

    /** The ids of the public API that something here already stands for. */
    Set<String> covered(EntryKind kind);

    /** The ones that were already here are changed. */
    void save(List<Entry> entries);

    int countOf(AccountId owner);

    /** Only the ones that have any. */
    Map<String, Integer> countOfEachBook();

    void delete(EntryId id);
}
