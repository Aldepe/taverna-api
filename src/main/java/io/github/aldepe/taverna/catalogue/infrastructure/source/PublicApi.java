package io.github.aldepe.taverna.catalogue.infrastructure.source;

import io.github.aldepe.taverna.catalogue.application.ContentProviderPort;
import io.github.aldepe.taverna.catalogue.domain.Entry;
import io.github.aldepe.taverna.catalogue.domain.EntryKind;
import io.github.aldepe.taverna.catalogue.domain.EntrySource;
import io.github.aldepe.taverna.catalogue.domain.Origin.EntryLanguage;
import io.github.aldepe.taverna.catalogue.domain.Origin.Published;
import io.github.aldepe.taverna.catalogue.domain.Sheet;
import io.github.aldepe.taverna.catalogue.domain.SourceId;
import io.github.aldepe.taverna.catalogue.domain.SourceState.SourceTrouble;
import java.time.Clock;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import tools.jackson.databind.JsonNode;

/** dnd5eapi.co, which has the same contents in English. */
class PublicApi implements ContentProviderPort {

    private static final String PATH = "/api/2024/";
    private static final Map<EntryKind, String> FOLDERS = Map.of(
            EntryKind.MONSTER, "monsters",
            EntryKind.SPELL, "spells",
            EntryKind.EQUIPMENT, "equipment",
            EntryKind.MAGIC_ITEM, "magic-items",
            EntryKind.RULE, "conditions");

    private static final Pattern ID = Pattern.compile("[a-z0-9-]{1,100}");

    private final Courier courier;
    private final Clock clock;

    PublicApi(Courier courier, Clock clock) {
        this.courier = courier;
        this.clock = clock;
    }

    @Override
    public SourceId source() {
        return SourceId.of(EntrySource.PUBLIC_API);
    }

    /** It does not say it anywhere. */
    @Override
    public Optional<String> edition() {
        return Optional.empty();
    }

    @Override
    public List<Reference> list() {
        return FOLDERS.keySet().stream().sorted().flatMap(this::list).toList();
    }

    private Stream<Reference> list(EntryKind kind) {
        return get(FOLDERS.get(kind))
                .path("results")
                .valueStream()
                .map(each -> each.path("index").asString())
                .filter(id -> ID.matcher(id).matches())
                .map(id -> new Reference(kind, id));
    }

    @Override
    public List<Entry> read(List<Reference> which) {
        return which.stream().map(this::read).toList();
    }

    private Entry read(Reference which) {
        var answer = get(FOLDERS.get(which.kind()) + "/" + which.id());
        try {
            var name = answer.path("name").asString();
            var origin = new Published(
                    source(),
                    which.id(),
                    Set.of(which.id()),
                    SpanishDocument.RULESET,
                    SpanishDocument.VERSION,
                    EntryLanguage.ENGLISH,
                    SpanishDocument.LICENCE,
                    Optional.empty(),
                    clock.instant());
            return Entry.published(name, name, origin, sheetOf(which.kind(), answer));
        } catch (RuntimeException e) {
            throw new ProviderException(SourceTrouble.NOT_UNDERSTOOD, which + " is not like the others", e);
        }
    }

    private static Sheet sheetOf(EntryKind kind, JsonNode answer) {
        return switch (kind) {
            case MONSTER -> EnglishMonster.read(answer);
            case SPELL -> EnglishThings.spell(answer);
            case EQUIPMENT -> EnglishThings.equipment(answer);
            case MAGIC_ITEM -> EnglishThings.magicItem(answer);
            case RULE -> EnglishThings.condition(answer);
            // The document already has all of these.
            case CLASS, SUBCLASS, SPECIES, BACKGROUND, FEAT -> throw new IllegalArgumentException(kind.toString());
        };
    }

    private JsonNode get(String what) {
        return courier.get(PATH + what);
    }
}
