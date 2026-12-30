package io.github.aldepe.taverna.heroes.domain;

import static java.util.stream.Collectors.toMap;

import io.github.aldepe.taverna.rulebook.Beast;
import io.github.aldepe.taverna.rulebook.HeroOption;
import io.github.aldepe.taverna.rulebook.Part;
import io.github.aldepe.taverna.rulebook.SpellCard;
import io.github.aldepe.taverna.rulebook.ThingCard;
import io.github.aldepe.taverna.shared.EntryId;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/** What there is at hand in the catalogue to work out one character. What is not there any more is as if it had never been. */
public record Rulebook(
        Map<EntryId, Part> parts,
        Map<EntryId, SpellCard> spells,
        Map<EntryId, ThingCard> things,
        Optional<Beast> beast) {

    /** One of the things that a character is made of, when it is of the kind that was expected. */
    record Found<T extends HeroOption>(EntryId id, String name, T option) {}

    public Rulebook {
        Objects.requireNonNull(beast, "beast");
        parts = Map.copyOf(parts);
        spells = Map.copyOf(spells);
        things = Map.copyOf(things);
    }

    public static Rulebook of(List<Part> parts, List<SpellCard> spells, List<ThingCard> things, Optional<Beast> beast) {
        return new Rulebook(
                byId(parts.stream(), Part::id),
                byId(spells.stream(), SpellCard::id),
                byId(things.stream(), ThingCard::id),
                beast);
    }

    private static <T> Map<EntryId, T> byId(Stream<T> some, Function<T, EntryId> id) {
        return some.collect(toMap(id, it -> it, (one, same) -> one));
    }

    <T extends HeroOption> Optional<Found<T>> find(EntryId id, Class<T> kind) {
        return Optional.ofNullable(parts.get(id))
                .filter(part -> kind.isInstance(part.option()))
                .map(part -> new Found<>(id, part.name(), kind.cast(part.option())));
    }

    /** What somebody picks from the catalogue is saved with its identifier. Anything else is not from there. */
    static Optional<EntryId> idIn(String pick) {
        try {
            return Optional.of(new EntryId(UUID.fromString(pick)));
        } catch (IllegalArgumentException notAnId) {
            return Optional.empty();
        }
    }

    /** The name of a thing that somebody has picked, or what they have written instead. */
    String nameOfThing(String pick) {
        return idIn(pick).map(things::get).map(ThingCard::name).orElse(pick);
    }

    static String joined(Stream<String> names) {
        return names.filter(name -> !name.isBlank()).collect(Collectors.joining(", "));
    }
}
