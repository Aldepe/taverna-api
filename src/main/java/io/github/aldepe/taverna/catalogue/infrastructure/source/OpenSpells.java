package io.github.aldepe.taverna.catalogue.infrastructure.source;

import io.github.aldepe.taverna.catalogue.domain.EntryKind;
import io.github.aldepe.taverna.catalogue.domain.EntrySource;
import io.github.aldepe.taverna.catalogue.domain.Origin.Published;
import io.github.aldepe.taverna.rulebook.Change;
import io.github.aldepe.taverna.rulebook.CharacterClass;
import io.github.aldepe.taverna.shared.EntryId;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Supplier;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/** Finds the spells that a book names: the ones of the document, and the ones of the book itself. */
final class OpenSpells {

    /** A spell of the document, which the open books call by its name in English. */
    record Known(EntryId id, List<CharacterClass> classes) {}

    /** "| 3rd | *blur*, *gust of wind* |". */
    private static final Pattern ROW =
            Pattern.compile("^\\|\\s*(\\d+)(?:st|nd|rd|th)?\\s*\\|([^|]+)\\|\\s*$", Pattern.MULTILINE);

    /** The spells of a table like this are only added to the ones that somebody can choose. */
    private static final Pattern ONLY_FOR_THE_LIST = Pattern.compile("\\|\\s*Spell Level", Pattern.CASE_INSENSITIVE);

    private static final Pattern NOT_IN_A_KEY = Pattern.compile("[^a-z0-9]+");

    private final String book;
    private final Map<String, Known> document;
    private final Supplier<Set<String>> own;

    OpenSpells(String book, Map<String, Known> document, Supplier<Set<String>> own) {
        this.book = book;
        this.document = document;
        this.own = own;
    }

    List<CharacterClass> whoCasts(String name) {
        return Optional.ofNullable(document.get(name.toLowerCase(Locale.ROOT)))
                .map(Known::classes)
                .orElse(List.of());
    }

    /** The ones that a feature gives, each one from its level. The ones that are nowhere are still in the text. */
    List<Change> in(String text, int level) {
        if (ONLY_FOR_THE_LIST.matcher(text).find()) {
            return List.of();
        }
        return ROW.matcher(text)
                .results()
                .flatMap(row -> Stream.of(row.group(2).split(","))
                        .flatMap(name -> find(name).stream())
                        .<Change>map(spell -> new Change.Grants(
                                Math.max(level, Integer.parseInt(row.group(1))), spell, Optional.empty())))
                .toList();
    }

    private Optional<EntryId> find(String written) {
        var name = written.replace("*", "").strip().toLowerCase(Locale.ROOT);
        var key = book + "_" + slug(name);
        return Optional.ofNullable(document.get(name))
                .map(Known::id)
                .or(() -> own.get().contains(key)
                        ? Optional.of(Published.idFor(EntrySource.OPEN5E, EntryKind.SPELL, key))
                        : Optional.empty());
    }

    static String slug(String name) {
        return NOT_IN_A_KEY
                .matcher(name.toLowerCase(Locale.ROOT).replaceAll("['’]", ""))
                .replaceAll("-")
                .replaceAll("^-|-$", "");
    }
}
