package io.github.aldepe.taverna.catalogue.infrastructure.source;

import io.github.aldepe.taverna.catalogue.application.ContentProviderPort;
import io.github.aldepe.taverna.catalogue.domain.Book;
import io.github.aldepe.taverna.catalogue.domain.Entry;
import io.github.aldepe.taverna.catalogue.domain.EntryKind;
import io.github.aldepe.taverna.catalogue.domain.HeroSheet;
import io.github.aldepe.taverna.catalogue.domain.Origin.EntryLanguage;
import io.github.aldepe.taverna.catalogue.domain.Origin.Published;
import io.github.aldepe.taverna.catalogue.domain.Sheet;
import io.github.aldepe.taverna.catalogue.domain.SourceId;
import io.github.aldepe.taverna.catalogue.domain.SourceState.SourceTrouble;
import java.time.Clock;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import tools.jackson.databind.JsonNode;

/** One of the books with an open licence that open5e.com has. All of them are in English. */
class OpenBook implements ContentProviderPort {

    private static final Logger LOG = LoggerFactory.getLogger(OpenBook.class);
    private static final Pattern KEY = Pattern.compile("[a-z0-9_-]{1,100}");
    private static final int EVERYTHING = 2000;
    private static final Map<EntryKind, String> FOLDERS = Map.of(
            EntryKind.MONSTER, "creatures",
            EntryKind.SPELL, "spells",
            EntryKind.MAGIC_ITEM, "magicitems",
            EntryKind.CLASS, "classes",
            EntryKind.SUBCLASS, "classes",
            EntryKind.SPECIES, "species",
            EntryKind.BACKGROUND, "backgrounds",
            EntryKind.FEAT, "feats");

    private final Book book;
    private final Courier courier;
    private final Clock clock;
    private final Map<String, Unwritten> unwritten;
    private final OpenSpells spells;
    private final OpenHero heroes;
    private Set<String> ownSpells;

    OpenBook(
            Book book,
            Courier courier,
            Clock clock,
            Map<String, Unwritten> unwritten,
            Map<String, OpenSpells.Known> document) {
        this.book = book;
        this.courier = courier;
        this.clock = clock;
        this.unwritten = unwritten;
        this.spells = new OpenSpells(book.id(), document, this::ownSpells);
        this.heroes = new OpenHero(unwritten, spells);
    }

    @Override
    public SourceId source() {
        return book.source();
    }

    /** It does not say it anywhere. */
    @Override
    public Optional<String> edition() {
        return Optional.empty();
    }

    @Override
    public List<Reference> list() {
        return book.contents().keySet().stream()
                .sorted()
                .flatMap(kind -> all(kind, "key,subclass_of,subspecies_of")
                        .filter(it -> isOne(kind, it))
                        .map(it -> new Reference(kind, keyOf(it))))
                .toList();
    }

    /** The classes and their subclasses are together. The subspecies go inside of their species. */
    private static boolean isOne(EntryKind kind, JsonNode it) {
        var isASubclass =
                it.path("subclass_of").isString() || it.path("subclass_of").isObject();
        return KEY.matcher(keyOf(it)).matches()
                && switch (kind) {
                    case CLASS -> !isASubclass && !OpenHero.isOfTheDocument(keyOf(it));
                    case SUBCLASS -> isASubclass;
                    case SPECIES -> parentOf(it).isEmpty();
                    default -> true;
                };
    }

    private static String keyOf(JsonNode it) {
        return it.path("key").asString("");
    }

    private static String parentOf(JsonNode species) {
        var parent = species.path("subspecies_of");
        return parent.path("key").asString(parent.asString(""));
    }

    private Stream<JsonNode> all(EntryKind kind, String fields) {
        return ask(kind, "document__key=" + book.id() + (fields.isEmpty() ? "" : "&fields=" + fields));
    }

    private Stream<JsonNode> ask(EntryKind kind, String question) {
        return courier.get("/v2/" + FOLDERS.get(kind) + "/?" + question + "&format=json&limit=" + EVERYTHING)
                .path("results")
                .valueStream();
    }

    private Set<String> ownSpells() {
        if (ownSpells == null) {
            ownSpells = book.contents().containsKey(EntryKind.SPELL)
                    ? all(EntryKind.SPELL, "key").map(OpenBook::keyOf).collect(Collectors.toSet())
                    : Set.of();
        }
        return ownSpells;
    }

    @Override
    public List<Entry> read(List<Reference> which) {
        var entries = new ArrayList<Entry>();
        which.stream()
                .collect(Collectors.groupingBy(Reference::kind, Collectors.mapping(Reference::id, Collectors.toList())))
                .forEach((kind, keys) -> entries.addAll(read(kind, keys)));
        if (entries.isEmpty() && !which.isEmpty()) {
            throw new ProviderException(
                    SourceTrouble.NOT_UNDERSTOOD, "Nothing of " + book.id() + " is understood", null);
        }
        return entries;
    }

    private List<Entry> read(EntryKind kind, List<String> keys) {
        if (kind == EntryKind.SPECIES) {
            var species = all(kind, "").toList();
            return species.stream()
                    .filter(it -> keys.contains(keyOf(it)))
                    .flatMap(it -> toEntry(kind, it, kindsOf(it, species)).stream())
                    .toList();
        }
        return ask(kind, "key__in=" + String.join(",", keys))
                .flatMap(it -> toEntry(kind, it, List.of()).stream())
                .toList();
    }

    private static List<JsonNode> kindsOf(JsonNode it, List<JsonNode> all) {
        return all.stream().filter(other -> parentOf(other).equals(keyOf(it))).toList();
    }

    /** Anybody can write in that catalogue, so there can be something strange. The rest of the book is still good. */
    private Optional<Entry> toEntry(EntryKind kind, JsonNode it, List<JsonNode> kinds) {
        try {
            var name = it.path("name").asString();
            var origin = new Published(
                    source(),
                    keyOf(it),
                    Set.of(keyOf(it)),
                    rulesetOf(it),
                    book.title(),
                    EntryLanguage.ENGLISH,
                    String.join(" / ", book.licences()),
                    Optional.empty(),
                    clock.instant());
            return Optional.of(Entry.published(name, name, origin, sheetOf(kind, it, kinds)));
        } catch (RuntimeException e) {
            LOG.warn("{} of {} is not like the others: {}", keyOf(it), book.id(), e.toString());
            return Optional.empty();
        }
    }

    /** They were written for the rules of 2014, except the ones that say so. */
    private static String rulesetOf(JsonNode it) {
        var parent = it.path("subclass_of").path("key").asString("");
        var isNew = "5e-2024"
                        .equals(it.path("document")
                                .path("gamesystem")
                                .path("key")
                                .asString(""))
                || parent.startsWith("srd-2024_");
        return isNew ? SpanishDocument.RULESET : "2014";
    }

    private Sheet sheetOf(EntryKind kind, JsonNode it, List<JsonNode> kinds) {
        return switch (kind) {
            case MONSTER -> OpenMonster.read(it);
            case SPELL -> OpenThings.spell(it, spells.whoCasts(it.path("name").asString()));
            case MAGIC_ITEM -> OpenThings.magicItem(it);
            case CLASS -> new HeroSheet(new OpenClass(unwritten.get(keyOf(it)), heroes).read(it));
            case SUBCLASS -> new HeroSheet(heroes.subclass(it));
            case SPECIES -> new HeroSheet(heroes.species(it, kinds));
            case BACKGROUND -> new HeroSheet(heroes.background(it));
            case FEAT -> new HeroSheet(heroes.feat(it));
            // None of these books has anything like that.
            case EQUIPMENT, RULE -> throw new IllegalArgumentException(kind.toString());
        };
    }
}
