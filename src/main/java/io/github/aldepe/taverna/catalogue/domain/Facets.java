package io.github.aldepe.taverna.catalogue.domain;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * What somebody can choose from when they look for an entry. The category is the type of a monster, the school of a spell
 * or the kind of a thing. The level is also the challenge of a monster, which can be less than one. The words are other
 * ones that lead to it, and that are not in its name.
 */
public record Facets(
        String category,
        Optional<Double> level,
        List<MonsterSize> sizes,
        Optional<Rarity> rarity,
        List<CharacterClass> classes,
        String words) {

    public Facets {
        Objects.requireNonNull(category, "category");
        Objects.requireNonNull(level, "level");
        Objects.requireNonNull(rarity, "rarity");
        Objects.requireNonNull(words, "words");
        sizes = List.copyOf(sizes);
        classes = List.copyOf(classes);
    }

    static Facets of(Enum<?> category) {
        return new Facets(category.name(), Optional.empty(), List.of(), Optional.empty(), List.of(), "");
    }

    Facets withLevel(double newLevel) {
        return new Facets(category, Optional.of(newLevel), sizes, rarity, classes, words);
    }

    Facets withSizes(List<MonsterSize> newSizes) {
        return new Facets(category, level, newSizes, rarity, classes, words);
    }

    Facets withRarity(Rarity newRarity) {
        return new Facets(category, level, sizes, Optional.of(newRarity), classes, words);
    }

    Facets withClasses(List<CharacterClass> newClasses) {
        return new Facets(category, level, sizes, rarity, newClasses, words);
    }

    Facets withWords(String newWords) {
        return new Facets(category, level, sizes, rarity, classes, newWords);
    }
}
