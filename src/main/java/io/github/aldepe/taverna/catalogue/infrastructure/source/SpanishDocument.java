package io.github.aldepe.taverna.catalogue.infrastructure.source;

import io.github.aldepe.taverna.catalogue.application.ContentProviderPort;
import io.github.aldepe.taverna.catalogue.domain.Entry;
import io.github.aldepe.taverna.catalogue.domain.EntryKind;
import io.github.aldepe.taverna.catalogue.domain.EntrySource;
import io.github.aldepe.taverna.catalogue.domain.Origin.EntryLanguage;
import io.github.aldepe.taverna.catalogue.domain.Origin.Published;
import io.github.aldepe.taverna.catalogue.domain.SourceId;
import io.github.aldepe.taverna.catalogue.infrastructure.view.SheetJson;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Clock;
import java.time.Instant;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.BiFunction;
import java.util.stream.Stream;
import org.springframework.core.io.ClassPathResource;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;

/**
 * One of the official documents in Spanish. They are part of the application, in some files with an entry in each line.
 * There, the entries point at each other by their names in English.
 */
class SpanishDocument implements ContentProviderPort {

    static final String VERSION = "5.2.1";
    static final String RULESET = "2024";
    static final String LICENCE = "CC-BY-4.0";

    private static final String ID = "id";
    private static final String FOLDER = "catalogue/srd-5.2.1-es/";
    private static final Map<EntryKind, String> FILES = Map.ofEntries(
            Map.entry(EntryKind.MONSTER, "monsters.jsonl"),
            Map.entry(EntryKind.SPELL, "spells.jsonl"),
            Map.entry(EntryKind.EQUIPMENT, "equipment.jsonl"),
            Map.entry(EntryKind.MAGIC_ITEM, "magic-items.jsonl"),
            Map.entry(EntryKind.RULE, "rules.jsonl"),
            Map.entry(EntryKind.CLASS, "classes.jsonl"),
            Map.entry(EntryKind.SUBCLASS, "subclasses.jsonl"),
            Map.entry(EntryKind.SPECIES, "species.jsonl"),
            Map.entry(EntryKind.BACKGROUND, "backgrounds.jsonl"),
            Map.entry(EntryKind.FEAT, "feats.jsonl"));

    /** Where the sheet of something points at something else, and at what. */
    private static final Map<String, EntryKind> POINTERS = Map.of(
            "spell", EntryKind.SPELL,
            "suggested", EntryKind.SPELL,
            "thing", EntryKind.EQUIPMENT,
            "feat", EntryKind.FEAT,
            "class", EntryKind.CLASS);

    private final JsonMapper mapper;
    private final SheetJson sheets;
    private final Clock clock;

    SpanishDocument(JsonMapper mapper, SheetJson sheets, Clock clock) {
        this.mapper = mapper;
        this.sheets = sheets;
        this.clock = clock;
    }

    @Override
    public SourceId source() {
        return SourceId.of(EntrySource.SRD);
    }

    /** With other files, it is another edition, also when only a word has changed. */
    @Override
    public Optional<String> edition() {
        try {
            var digest = MessageDigest.getInstance("SHA-256");
            new TreeMap<>(FILES).values().forEach(file -> digest.update(contentOf(file)));
            return Optional.of(HexFormat.of().formatHex(digest.digest()));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    @Override
    public List<Reference> list() {
        return lines((kind, line) -> new Reference(kind, line.path(ID).asString()))
                .toList();
    }

    @Override
    public List<Entry> read(List<Reference> which) {
        var wanted = Set.copyOf(which);
        var now = clock.instant();
        return lines((kind, line) -> Optional.of(line)
                        .filter(it ->
                                wanted.contains(new Reference(kind, it.path(ID).asString())))
                        .map(it -> toEntry(kind, it, now)))
                .flatMap(Optional::stream)
                .toList();
    }

    private <T> Stream<T> lines(BiFunction<EntryKind, JsonNode, T> how) {
        return FILES.keySet().stream()
                .sorted()
                .flatMap(kind -> new String(contentOf(FILES.get(kind)), StandardCharsets.UTF_8)
                        .lines()
                        .map(line -> how.apply(kind, mapper.readTree(line))));
    }

    private Entry toEntry(EntryKind kind, JsonNode line, Instant now) {
        var origin = new Published(
                source(),
                line.path(ID).asString(),
                Set.copyOf(line.path("covers")
                        .valueStream()
                        .map(JsonNode::asString)
                        .toList()),
                RULESET,
                VERSION,
                EntryLanguage.SPANISH,
                LICENCE,
                Optional.of(line.path("page").asInt()),
                now);
        return Entry.published(
                line.path("name").asString(),
                line.path("english").asString(),
                origin,
                sheets.read(kind, kind.isOfACharacter() ? pointing(line.path("sheet")) : line.path("sheet")));
    }

    /** With the identifiers of the catalogue instead of the names. */
    private static JsonNode pointing(JsonNode it) {
        if (it instanceof ArrayNode list) {
            list.forEach(SpanishDocument::pointing);
        } else if (it instanceof ObjectNode sheet) {
            for (var name : List.copyOf(sheet.propertyNames())) {
                var value = sheet.get(name);
                var kind = POINTERS.get(name);
                if (kind == null) {
                    pointing(value);
                } else if (value instanceof ArrayNode list) {
                    var ids = list.valueStream()
                            .map(each -> idOf(kind, each.asString()))
                            .toList();
                    ids.forEach(sheet.putArray(name)::add);
                } else {
                    sheet.put(name, idOf(kind, value.asString()));
                }
            }
        }
        return it;
    }

    private static String idOf(EntryKind kind, String name) {
        return Published.idFor(EntrySource.SRD, kind, name).toString();
    }

    private static byte[] contentOf(String file) {
        try {
            return new ClassPathResource(FOLDER + file).getContentAsByteArray();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
