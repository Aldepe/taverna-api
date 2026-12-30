package io.github.aldepe.taverna.catalogue.application;

import static java.util.stream.Collectors.toMap;

import io.github.aldepe.taverna.catalogue.HeroCatalogue;
import io.github.aldepe.taverna.catalogue.domain.Entry;
import io.github.aldepe.taverna.catalogue.domain.EntryKind;
import io.github.aldepe.taverna.catalogue.domain.Question;
import io.github.aldepe.taverna.catalogue.domain.Reader;
import io.github.aldepe.taverna.catalogue.infrastructure.source.Documents;
import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.EntryId;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;

/** The whole catalogue that comes with the application, in memory. */
public final class Library implements EntryRepositoryPort {

    private static final Library SPANISH = new Library(Documents.inSpanish());

    private final Map<EntryId, Entry> entries;

    private Library(List<Entry> entries) {
        this.entries = entries.stream().collect(toMap(Entry::id, Function.identity()));
    }

    public static HeroCatalogue forTheSheets() {
        return new LendEntries(new Shelves(null, SPANISH), SPANISH);
    }

    public static List<Entry> everything() {
        return List.copyOf(SPANISH.entries.values());
    }

    public static EntryId idOf(EntryKind kind, String name) {
        return SPANISH.entries.values().stream()
                .filter(entry -> entry.kind() == kind && entry.name().equalsIgnoreCase(name))
                .map(Entry::id)
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("There is no " + kind + " called " + name));
    }

    @Override
    public Optional<Entry> find(EntryId id) {
        return Optional.ofNullable(entries.get(id));
    }

    @Override
    public List<Entry> find(Collection<EntryId> ids) {
        return ids.stream().map(entries::get).filter(Objects::nonNull).toList();
    }

    @Override
    public List<Entry> look(Reader reader, Question question) {
        throw new UnsupportedOperationException("Nobody looks for anything here");
    }

    @Override
    public Set<String> covered(EntryKind kind) {
        throw new UnsupportedOperationException("Nobody updates it");
    }

    @Override
    public void save(List<Entry> some) {
        throw new UnsupportedOperationException("Nobody writes in it");
    }

    @Override
    public int countOf(AccountId owner) {
        throw new UnsupportedOperationException("Nobody writes in it");
    }

    @Override
    public Map<String, Integer> countOfEachBook() {
        throw new UnsupportedOperationException("There are no books here");
    }

    @Override
    public void delete(EntryId id) {
        throw new UnsupportedOperationException("Nobody deletes anything");
    }
}
