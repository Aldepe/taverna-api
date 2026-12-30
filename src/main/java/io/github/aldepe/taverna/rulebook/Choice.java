package io.github.aldepe.taverna.rulebook;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * Something that a player has to decide about a feature. What there is to choose from is a suggestion: nobody stops them
 * from choosing something else. Up to is the challenge of the beasts that they can turn into.
 */
public record Choice(
        String key,
        Of of,
        Amount amount,
        int level,
        List<String> which,
        boolean fromTheClass,
        Optional<FeatCategory> category,
        Optional<SpellRange> spells,
        Optional<Amount> upTo,
        int most,
        List<Option> options) {

    /** The highest that a score usually gets to. */
    public static final int USUAL_MOST = 20;

    public enum Of {
        /** One of the options that are written here. */
        OPTION,
        SKILL,
        /** Among the ones where they are already proficient. */
        EXPERTISE,
        TOOL,
        SKILL_OR_TOOL,
        LANGUAGE,
        /** Whose property they know how to use. */
        MASTERY,
        FEAT,
        SPELL,
        /** With which one they cast what comes from here. */
        ABILITY,
        /** Each point goes to a score. */
        INCREASE,
        SUBCLASS,
        SIZE,
        /** One that they know how to turn into. */
        BEAST
    }

    /** Which spells there are to choose from. Without lists, the ones of all the classes. */
    public record SpellRange(List<CharacterClass> lists, int from, int to, boolean ritual, Optional<Free> free) {
        public SpellRange {
            Objects.requireNonNull(free, "free");
            lists = List.copyOf(lists);
        }
    }

    public Choice {
        Objects.requireNonNull(key, "key");
        Objects.requireNonNull(of, "of");
        Objects.requireNonNull(amount, "amount");
        Objects.requireNonNull(category, "category");
        Objects.requireNonNull(spells, "spells");
        Objects.requireNonNull(upTo, "upTo");
        which = List.copyOf(which);
        options = List.copyOf(options);
    }
}
