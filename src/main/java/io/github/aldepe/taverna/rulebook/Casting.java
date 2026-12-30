package io.github.aldepe.taverna.rulebook;

import io.github.aldepe.taverna.shared.EntryId;
import java.util.List;
import java.util.Objects;

/**
 * How a class casts spells. In each list there is a number for each level, and in the slots, one for each level of spell.
 * The suggested ones are the ones that the document recommends to begin.
 */
public record Casting(
        Kind kind,
        Ability ability,
        List<Integer> cantrips,
        List<Integer> prepared,
        List<List<Integer>> slots,
        List<EntryId> suggested) {

    public enum Kind {
        FULL,
        HALF,
        /** The ones who learn it from a subclass. */
        THIRD,
        /** All of its slots are of the same level, and they come back with a short rest. */
        PACT
    }

    public Casting {
        Objects.requireNonNull(kind, "kind");
        Objects.requireNonNull(ability, "ability");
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

    private static int at(List<Integer> numbers, int level) {
        return level < 1 || numbers.size() < level ? 0 : numbers.get(level - 1);
    }
}
