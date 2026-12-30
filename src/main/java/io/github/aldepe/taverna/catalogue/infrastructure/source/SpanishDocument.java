package io.github.aldepe.taverna.catalogue.infrastructure.source;

import io.github.aldepe.taverna.catalogue.application.ContentProviderPort;
import io.github.aldepe.taverna.catalogue.domain.Entry;
import io.github.aldepe.taverna.catalogue.domain.EntryKind;
import io.github.aldepe.taverna.catalogue.domain.EntrySource;
import io.github.aldepe.taverna.catalogue.domain.Origin.EntryLanguage;
import io.github.aldepe.taverna.catalogue.domain.Origin.Published;
import io.github.aldepe.taverna.catalogue.domain.SourceId;
import io.github.aldepe.taverna.catalogue.infrastructure.view.SheetJson;
import io.github.aldepe.taverna.rulebook.CharacterClass;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Clock;
import java.time.Instant;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.BiFunction;
import java.util.stream.Collectors;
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

    /** Which of them it is, and which file each kind has. */
    record Edition(EntrySource source, String folder, String ruleset, String version, Map<EntryKind, String> files) {

        /** The one of the rules that are played now. */
        static final Edition NEW = new Edition(
                EntrySource.SRD,
                "catalogue/srd-5.2.1-es/",
                RULESET,
                VERSION,
                Map.ofEntries(
                        Map.entry(EntryKind.MONSTER, "monsters.jsonl"),
                        Map.entry(EntryKind.SPELL, "spells.jsonl"),
                        Map.entry(EntryKind.EQUIPMENT, "equipment.jsonl"),
                        Map.entry(EntryKind.MAGIC_ITEM, "magic-items.jsonl"),
                        Map.entry(EntryKind.RULE, "rules.jsonl"),
                        Map.entry(EntryKind.CLASS, "classes.jsonl"),
                        Map.entry(EntryKind.SUBCLASS, "subclasses.jsonl"),
                        Map.entry(EntryKind.SPECIES, "species.jsonl"),
                        Map.entry(EntryKind.BACKGROUND, "backgrounds.jsonl"),
                        Map.entry(EntryKind.FEAT, "feats.jsonl")));

        /** Only what was left out of the new one, such as the orcs as monsters. */
        static final Edition OLD = new Edition(
                EntrySource.SRD_2014,
                "catalogue/srd-5.1-es/",
                "2014",
                "5.1",
                Map.of(EntryKind.MONSTER, "monsters.jsonl", EntryKind.SPECIES, "species.jsonl"));
    }

    /** Where the sheet of something points at something else, and at what. */
    private static final Map<String, EntryKind> POINTERS = Map.of(
            "spell", EntryKind.SPELL,
            "suggested", EntryKind.SPELL,
            "thing", EntryKind.EQUIPMENT,
            "feat", EntryKind.FEAT,
            "class", EntryKind.CLASS);

    private final Edition edition;
    private final JsonMapper mapper;
    private final SheetJson sheets;
    private final Clock clock;

    SpanishDocument(Edition edition, JsonMapper mapper, SheetJson sheets, Clock clock) {
        this.edition = edition;
        this.mapper = mapper;
        this.sheets = sheets;
        this.clock = clock;
    }

    @Override
    public SourceId source() {
        return SourceId.of(edition.source());
    }

    /** With other files, it is another edition, also when only a word has changed. */
    @Override
    public Optional<String> edition() {
        try {
            var digest = MessageDigest.getInstance("SHA-256");
            new TreeMap<>(edition.files()).values().forEach(file -> digest.update(contentOf(file)));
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
        return edition.files().keySet().stream()
                .sorted()
                .flatMap(kind -> new String(contentOf(edition.files().get(kind)), StandardCharsets.UTF_8)
                        .lines()
                        .map(line -> how.apply(kind, mapper.readTree(line))));
    }

    /** Other books name them, and they are all in English. */
    Map<String, OpenSpells.Known> spellsByTheirNameInEnglish() {
        return new String(contentOf(edition.files().get(EntryKind.SPELL)), StandardCharsets.UTF_8)
                .lines()
                .map(mapper::readTree)
                .collect(Collectors.toMap(
                        line -> line.path("english").asString().toLowerCase(Locale.ROOT),
                        line -> new OpenSpells.Known(
                                Published.idFor(
                                        edition.source(),
                                        EntryKind.SPELL,
                                        line.path(ID).asString()),
                                line.path("sheet")
                                        .path("classes")
                                        .valueStream()
                                        .map(name -> CharacterClass.valueOf(name.asString()))
                                        .toList())));
    }

    private Entry toEntry(EntryKind kind, JsonNode line, Instant now) {
        var origin = new Published(
                source(),
                line.path(ID).asString(),
                Set.copyOf(line.path("covers")
                        .valueStream()
                        .map(JsonNode::asString)
                        .toList()),
                edition.ruleset(),
                edition.version(),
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

    private byte[] contentOf(String file) {
        try {
            return new ClassPathResource(edition.folder() + file).getContentAsByteArray();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
