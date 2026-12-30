package io.github.aldepe.taverna.catalogue.domain;

import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

/** What somebody is looking for in the catalogue. What is empty does not matter to them. */
public record Question(
        List<String> words,
        Set<EntryKind> kinds,
        Set<String> categories,
        Optional<Double> from,
        Optional<Double> to,
        Optional<MonsterSize> size,
        Optional<Rarity> rarity,
        Optional<CharacterClass> forClass,
        boolean onlyOwn,
        int limit) {

    public static final int MOST = 1000;

    public Question {
        words = List.copyOf(words);
        kinds = Set.copyOf(kinds);
        categories = Set.copyOf(categories);
        Objects.requireNonNull(from, "from");
        Objects.requireNonNull(to, "to");
        Objects.requireNonNull(size, "size");
        Objects.requireNonNull(rarity, "rarity");
        Objects.requireNonNull(forClass, "forClass");
        limit = Math.clamp(limit, 1, MOST);
    }

    /** All of them of a kind. */
    public static Question everything(EntryKind kind) {
        return new Question(
                List.of(),
                Set.of(kind),
                Set.of(),
                Optional.empty(),
                Optional.empty(),
                Optional.empty(),
                Optional.empty(),
                Optional.empty(),
                false,
                MOST);
    }
}
