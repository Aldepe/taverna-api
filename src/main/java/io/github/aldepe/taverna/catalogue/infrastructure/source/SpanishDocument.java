package io.github.aldepe.taverna.catalogue.infrastructure.source;

import io.github.aldepe.taverna.catalogue.application.ContentProviderPort;
import io.github.aldepe.taverna.catalogue.domain.Entry;
import io.github.aldepe.taverna.catalogue.domain.EntryKind;
import io.github.aldepe.taverna.catalogue.domain.EntrySource;
import io.github.aldepe.taverna.catalogue.domain.Origin.EntryLanguage;
import io.github.aldepe.taverna.catalogue.domain.Origin.Published;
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
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** The official document in Spanish. It is part of the application, in five files with an entry in each line. */
@Component
class SpanishDocument implements ContentProviderPort {

    static final String VERSION = "5.2.1";
    static final String RULESET = "2024";
    static final String LICENCE = "CC-BY-4.0";

    private static final String ID = "id";
    private static final String FOLDER = "catalogue/srd-5.2.1-es/";
    private static final Map<EntryKind, String> FILES = Map.of(
            EntryKind.MONSTER, "monsters.jsonl",
            EntryKind.SPELL, "spells.jsonl",
            EntryKind.EQUIPMENT, "equipment.jsonl",
            EntryKind.MAGIC_ITEM, "magic-items.jsonl",
            EntryKind.RULE, "rules.jsonl");

    private final JsonMapper mapper;
    private final SheetJson sheets;
    private final Clock clock;

    SpanishDocument(JsonMapper mapper, SheetJson sheets, Clock clock) {
        this.mapper = mapper;
        this.sheets = sheets;
        this.clock = clock;
    }

    @Override
    public EntrySource source() {
        return EntrySource.SRD;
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
                EntrySource.SRD,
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
                sheets.read(kind, line.path("sheet")));
    }

    private static byte[] contentOf(String file) {
        try {
            return new ClassPathResource(FOLDER + file).getContentAsByteArray();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
