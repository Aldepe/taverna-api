package io.github.aldepe.taverna.catalogue.domain;

import io.github.aldepe.taverna.catalogue.domain.Origin.EntryLanguage;
import io.github.aldepe.taverna.rulebook.CharacterClass;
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
        Optional<Rarity> rarity,
        Optional<CharacterClass> forClass,
        Optional<EntryLanguage> language,
        Optional<String> ruleset,
        boolean onlyOwn,
        int limit) {

    public static final int MOST = 1000;

    public Question {
        words = List.copyOf(words);
        kinds = Set.copyOf(kinds);
        categories = Set.copyOf(categories);
        Objects.requireNonNull(from, "from");
        Objects.requireNonNull(to, "to");
        Objects.requireNonNull(rarity, "rarity");
        Objects.requireNonNull(forClass, "forClass");
        Objects.requireNonNull(language, "language");
        Objects.requireNonNull(ruleset, "ruleset");
        limit = Math.clamp(limit, 1, MOST);
    }
}
