package io.github.aldepe.taverna.catalogue.application;

import io.github.aldepe.taverna.catalogue.application.ContentProviderPort.Reference;
import io.github.aldepe.taverna.catalogue.domain.CatalogueProblem;
import io.github.aldepe.taverna.catalogue.domain.Entry;
import io.github.aldepe.taverna.catalogue.domain.EntryKind;
import io.github.aldepe.taverna.catalogue.domain.EntrySource;
import io.github.aldepe.taverna.catalogue.domain.SourceState;
import io.github.aldepe.taverna.catalogue.domain.SourceState.SourceTrouble;
import io.github.aldepe.taverna.shared.RefusedException;
import io.github.aldepe.taverna.shared.UseCase;
import java.time.Clock;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Each step of bringing what a source has. They are separate because the slow part, asking for it, is between them. */
@UseCase
public class KeepUpToDate {

    private final SourceRepositoryPort sources;
    private final EntryRepositoryPort entries;
    private final Clock clock;

    KeepUpToDate(SourceRepositoryPort sources, EntryRepositoryPort entries, Clock clock) {
        this.sources = sources;
        this.entries = entries;
        this.clock = clock;
    }

    /** Only one at a time, and not one right after another. */
    public void begin(EntrySource source) {
        var now = clock.instant();
        var before = sources.find(source);
        if (before.filter(state -> !state.canBegin(now)).isPresent()) {
            throw new RefusedException(CatalogueProblem.ALREADY_UPDATING);
        }
        sources.save(before.map(state -> state.again(now)).orElseGet(() -> SourceState.beginning(source, now)));
    }

    public boolean hasEdition(EntrySource source, String edition) {
        return sources.find(source)
                .filter(state -> state.edition().equals(edition))
                .isPresent();
    }

    public boolean isOld(EntrySource source) {
        return sources.find(source).map(state -> state.isOld(clock.instant())).orElse(true);
    }

    /** The ones that nothing in the catalogue stands for yet. */
    public List<Reference> missing(List<Reference> everything) {
        Map<EntryKind, Set<String>> covered = new EnumMap<>(EntryKind.class);
        return everything.stream()
                .filter(each ->
                        !covered.computeIfAbsent(each.kind(), entries::covered).contains(each.id()))
                .toList();
    }

    public void keep(List<Entry> some) {
        entries.save(some);
    }

    public void done(EntrySource source, String edition, int added) {
        sources.save(sources.find(source).orElseThrow().done(clock.instant(), edition, added));
    }

    public void failed(EntrySource source, SourceTrouble trouble) {
        sources.save(sources.find(source).orElseThrow().failed(clock.instant(), trouble));
    }

    /** If the application was closed in the middle, nobody is doing it any more. */
    public void forgetInterrupted() {
        sources.all().stream()
                .filter(SourceState::isRunning)
                .forEach(state -> sources.save(state.failed(clock.instant(), SourceTrouble.INTERRUPTED)));
    }
}
