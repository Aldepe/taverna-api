package io.github.aldepe.taverna.rulebook;

import io.github.aldepe.taverna.shared.EntryId;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * How a class casts spells, and from the list of which class they are. For each level there is a number of cantrips and
 * of prepared spells, and in the slots, one for each level of spell. The suggested ones are the ones that the document
 * recommends to begin.
 */
public record Casting(
        Kind kind,
        Ability ability,
        CharacterClass list,
        List<Integer> cantrips,
        List<Integer> prepared,
        List<List<Integer>> slots,
        List<EntryId> suggested,
        Optional<Book> book) {

    public enum Kind {
        FULL,
        HALF,
        /** The ones who learn it from a subclass. */
        THIRD,
        /** All of its slots are of the same level, and they come back with a short rest. */
        PACT
    }

    /** Where a wizard writes the spells that they learn. They only prepare the ones that are in it. */
    public record Book(int first, int eachLevel) {

        public int sizeAt(int level) {
            return level < 1 ? 0 : first + eachLevel * (level - 1);
        }
    }

    public Casting {
        Objects.requireNonNull(kind, "kind");
        Objects.requireNonNull(ability, "ability");
        Objects.requireNonNull(list, "list");
        Objects.requireNonNull(book, "book");
        cantrips = List.copyOf(cantrips);
        prepared = List.copyOf(prepared);
        slots = slots.stream().map(List::copyOf).toList();
        suggested = List.copyOf(suggested);
    }

    public int cantripsAt(int level) {
        return at(cantrips, level);
    }

    public int preparedAt(int level) {
        return at(prepared, level);
    }

    public List<Integer> slotsAt(int level) {
        return level < 1 || slots.size() < level ? List.of() : slots.get(level - 1);
    }

    /** The best spells that whoever has this level can learn. */
    public int bestSpellAt(int level) {
        return slotsAt(level).size();
    }

    private static int at(List<Integer> numbers, int level) {
        return level < 1 || numbers.size() < level ? 0 : numbers.get(level - 1);
    }
}
