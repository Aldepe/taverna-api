package io.github.aldepe.taverna.catalogue.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.github.aldepe.taverna.catalogue.application.ContentProviderPort.ProviderException;
import io.github.aldepe.taverna.catalogue.application.ContentProviderPort.Reference;
import io.github.aldepe.taverna.catalogue.domain.CatalogueProblem;
import io.github.aldepe.taverna.catalogue.domain.Entry;
import io.github.aldepe.taverna.catalogue.domain.EntryKind;
import io.github.aldepe.taverna.catalogue.domain.EntrySource;
import io.github.aldepe.taverna.catalogue.domain.Origin.EntryLanguage;
import io.github.aldepe.taverna.catalogue.domain.Origin.Published;
import io.github.aldepe.taverna.catalogue.domain.Question;
import io.github.aldepe.taverna.catalogue.domain.Rule;
import io.github.aldepe.taverna.catalogue.domain.RuleFamily;
import io.github.aldepe.taverna.catalogue.domain.SourceState;
import io.github.aldepe.taverna.catalogue.domain.SourceState.SourceStatus;
import io.github.aldepe.taverna.catalogue.domain.SourceState.SourceTrouble;
import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.EntryId;
import io.github.aldepe.taverna.shared.RefusedException;
import io.github.aldepe.taverna.shared.Viewer;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

class CatalogueUpdateTest {

    private Instant now = Instant.parse("2026-12-30T18:00:00Z");
    private final Map<EntryId, Entry> saved = new HashMap<>();
    private final Map<EntrySource, SourceState> states = new HashMap<>();
    private final KeepUpToDate keep = new KeepUpToDate(new States(), new Entries(), new Clock() {
        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return now;
        }
    });
    private final CatalogueUpdate update = new CatalogueUpdate(keep);

    @Test
    void theDocumentIsReadOnlyWhenItHasChanged() {
        var document = new Provider(EntrySource.SRD, "one", "agarrado", "cegado");

        update.takeAll(document);
        update.takeAll(document);
        assertThat(saved).hasSize(2);
        assertThat(document.asked).isEqualTo(1);

        update.takeAll(new Provider(EntrySource.SRD, "two", "agarrado", "cegado", "aturdido"));
        assertThat(saved).hasSize(3);
        assertThat(states.get(EntrySource.SRD).edition()).isEqualTo("two");
        assertThat(states.get(EntrySource.SRD).added()).isEqualTo(3);
    }

    @Test
    void fromTheApiOnlyComesWhatNobodyHasInSpanish() {
        update.takeAll(new Provider(EntrySource.SRD, "one", "grappled", "blinded"));
        var api = new Provider(EntrySource.PUBLIC_API, null, "grappled", "blinded", "dazed");

        keep.begin(EntrySource.PUBLIC_API);
        update.takeWhatIsMissing(api);

        assertThat(api.read).containsExactly("dazed");
        assertThat(saved.values()).extracting(Entry::name).contains("dazed").hasSize(3);
        assertThat(states.get(EntrySource.PUBLIC_API).added()).isEqualTo(1);

        now = now.plus(Duration.ofDays(8));
        keep.begin(EntrySource.PUBLIC_API);
        update.takeWhatIsMissing(api);
        assertThat(api.read).as("it is not asked for again").containsExactly("dazed");
    }

    @Test
    void whenTheApiFailsInTheMiddleWhatHadArrivedStays() {
        var names = IntStream.range(0, 30).mapToObj(i -> "rule-" + i).toArray(String[]::new);
        var api = new Provider(EntrySource.PUBLIC_API, null, names);
        api.failsAt = "rule-25";

        keep.begin(EntrySource.PUBLIC_API);
        update.takeWhatIsMissing(api);

        assertThat(saved).hasSize(20);
        assertThat(states.get(EntrySource.PUBLIC_API).state()).isEqualTo(SourceStatus.FAILED);
        assertThat(states.get(EntrySource.PUBLIC_API).trouble()).contains(SourceTrouble.UNREACHABLE);
        assertThat(states.get(EntrySource.PUBLIC_API).succeededAt()).isEmpty();

        api.failsAt = "";
        now = now.plus(Duration.ofMinutes(2));
        keep.begin(EntrySource.PUBLIC_API);
        update.takeWhatIsMissing(api);
        assertThat(saved).hasSize(30);
        assertThat(states.get(EntrySource.PUBLIC_API).added()).isEqualTo(10);
    }

    @Test
    void twoPeopleDoNotAskAtTheSameTime() {
        keep.begin(EntrySource.PUBLIC_API);

        assertThatThrownBy(() -> keep.begin(EntrySource.PUBLIC_API))
                .isInstanceOfSatisfying(
                        RefusedException.class,
                        refused -> assertThat(refused.reason()).isEqualTo(CatalogueProblem.ALREADY_UPDATING));
    }

    @Test
    void ifTheApplicationWasClosedInTheMiddleItCanBeginAgain() {
        keep.begin(EntrySource.SRD);

        keep.forgetInterrupted();
        update.takeAll(new Provider(EntrySource.SRD, "one", "agarrado"));

        assertThat(states.get(EntrySource.SRD).state()).isEqualTo(SourceStatus.DONE);
    }

    /** Has a few rules, and counts how many times it is asked. */
    private final class Provider implements ContentProviderPort {

        private final EntrySource source;
        private final String edition;
        private final List<String> rules;
        private final List<String> read = new ArrayList<>();
        private int asked;
        private String failsAt = "";

        Provider(EntrySource source, String edition, String... rules) {
            this.source = source;
            this.edition = edition;
            this.rules = List.of(rules);
        }

        @Override
        public EntrySource source() {
            return source;
        }

        @Override
        public Optional<String> edition() {
            return Optional.ofNullable(edition);
        }

        @Override
        public List<Reference> list() {
            return rules.stream()
                    .map(rule -> new Reference(EntryKind.RULE, rule))
                    .toList();
        }

        @Override
        public List<Entry> read(List<Reference> which) {
            asked++;
            return which.stream().map(this::read).toList();
        }

        private Entry read(Reference which) {
            if (which.id().equals(failsAt)) {
                throw new ProviderException(SourceTrouble.UNREACHABLE, "There is no connection", null);
            }
            read.add(which.id());
            var origin = new Published(
                    source,
                    which.id(),
                    Set.of(which.id()),
                    "2024",
                    "5.2.1",
                    EntryLanguage.SPANISH,
                    "CC-BY-4.0",
                    Optional.empty(),
                    now);
            return Entry.published(which.id(), "", origin, new Rule(RuleFamily.CONDITION, "", "…"));
        }
    }

    private final class States implements SourceRepositoryPort {

        @Override
        public List<SourceState> all() {
            return List.copyOf(states.values());
        }

        @Override
        public Optional<SourceState> find(EntrySource source) {
            return Optional.ofNullable(states.get(source));
        }

        @Override
        public void save(SourceState state) {
            states.put(state.source(), state);
        }
    }

    private final class Entries implements EntryRepositoryPort {

        @Override
        public Optional<Entry> find(EntryId id) {
            return Optional.ofNullable(saved.get(id));
        }

        @Override
        public List<Entry> look(Viewer viewer, Question question) {
            throw new UnsupportedOperationException("Nobody looks for anything while it is updated");
        }

        @Override
        public Set<String> covered(EntryKind kind) {
            return saved.values().stream()
                    .filter(entry -> entry.kind() == kind)
                    .map(entry -> ((Published) entry.origin()).covers())
                    .flatMap(Set::stream)
                    .collect(Collectors.toSet());
        }

        @Override
        public void save(List<Entry> entries) {
            entries.forEach(entry -> saved.put(entry.id(), entry));
        }

        @Override
        public int countOf(AccountId owner) {
            throw new UnsupportedOperationException("Nobody writes a monster here");
        }

        @Override
        public void delete(EntryId id) {
            throw new UnsupportedOperationException("What is published is never deleted");
        }
    }
}
