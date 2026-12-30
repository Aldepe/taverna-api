package io.github.aldepe.taverna.heroes.domain;

import io.github.aldepe.taverna.rulebook.Ability;
import io.github.aldepe.taverna.rulebook.HeroClass;
import io.github.aldepe.taverna.shared.EntryId;
import io.github.aldepe.taverna.shared.RefusedException;
import io.github.aldepe.taverna.shared.Texts;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Everything that a player has decided about their character. No number of the sheet is here: they all come out of this.
 *
 * <p>What they have picked is under the path of the choice that asked for it: what gives it, its feature and its choice.
 * If what they picked asks for something else, that is under its own path, which is longer.
 */
public record Build(
        Optional<EntryId> species,
        Optional<EntryId> background,
        Map<Ability, Integer> scores,
        List<ClassLevel> levels,
        Map<String, List<String>> picks,
        List<Belonging> things,
        Purse purse,
        List<OwnTrait> traits,
        List<Adjustment> adjustments,
        Map<BiographyLine, String> biography) {

    public static final Build EMPTY = new Build(
            Optional.empty(),
            Optional.empty(),
            Map.of(),
            List.of(),
            Map.of(),
            List.of(),
            Purse.EMPTY,
            List.of(),
            List.of(),
            Map.of());

    static final int USUAL_SCORE = 10;

    private static final int HIGHEST_SCORE = 30;
    private static final int BIGGEST_DIE = 20;
    private static final int MOST_THINGS = 400;
    private static final int MOST_CHOICES = 400;
    private static final int MOST_PICKS = 80;
    private static final int LONGEST_PATH = 600;
    private static final int LONGEST_PICK = 120;
    private static final int MOST_OF_THE_REST = 60;
    private static final int MAX_LINE_LENGTH = 20_000;

    /** One more level in a class. The die is the one that was rolled for its hit points, when somebody did it. */
    public record ClassLevel(EntryId heroClass, Optional<Integer> die) {

        public ClassLevel {
            Objects.requireNonNull(heroClass, "heroClass");
            if (die.filter(value -> value < 1 || value > BIGGEST_DIE).isPresent()) {
                throw new RefusedException(HeroProblem.HERO_NOT_VALID);
            }
        }
    }

    public Build {
        Objects.requireNonNull(species, "species");
        Objects.requireNonNull(background, "background");
        Objects.requireNonNull(purse, "purse");
        scores = Map.copyOf(scores);
        levels = List.copyOf(levels);
        picks = copyOf(picks);
        things = List.copyOf(things);
        traits = List.copyOf(traits);
        adjustments = List.copyOf(adjustments);
        biography = written(biography);
        var fits = scores.values().stream().allMatch(score -> score >= 1 && score <= HIGHEST_SCORE)
                && levels.size() <= HeroClass.LEVELS
                && things.size() <= MOST_THINGS
                && traits.size() <= MOST_OF_THE_REST
                && adjustments.size() <= MOST_OF_THE_REST
                && picks.size() <= MOST_CHOICES
                && picks.entrySet().stream().allMatch(it -> isReasonable(it.getKey(), it.getValue()));
        if (!fits) {
            throw new RefusedException(HeroProblem.HERO_NOT_VALID);
        }
    }

    private static Map<String, List<String>> copyOf(Map<String, List<String>> picks) {
        return picks.entrySet().stream()
                .filter(it -> !it.getValue().isEmpty())
                .collect(Collectors.toUnmodifiableMap(Map.Entry::getKey, it -> List.copyOf(it.getValue())));
    }

    private static boolean isReasonable(String path, List<String> picked) {
        return path.length() <= LONGEST_PATH
                && picked.size() <= MOST_PICKS
                && picked.stream().allMatch(each -> each.length() <= LONGEST_PICK);
    }

    private static Map<BiographyLine, String> written(Map<BiographyLine, String> lines) {
        var some = new EnumMap<BiographyLine, String>(BiographyLine.class);
        lines.forEach((line, text) -> {
            var clean = Texts.paragraphs(text, MAX_LINE_LENGTH, HeroProblem.TEXT_TOO_LONG);
            if (!clean.isEmpty()) {
                some.put(line, clean);
            }
        });
        return Map.copyOf(some);
    }

    /** Everything of the catalogue that it names, whatever it is. */
    public Set<EntryId> mentioned() {
        return Stream.of(
                        species.stream(),
                        background.stream(),
                        levels.stream().map(ClassLevel::heroClass),
                        things.stream().flatMap(thing -> thing.kind().stream()),
                        picks.values().stream().flatMap(List::stream).flatMap(pick -> Rulebook.idIn(pick).stream()))
                .flatMap(it -> it)
                .collect(Collectors.toUnmodifiableSet());
    }

    List<String> pickedAt(String path) {
        return picks.getOrDefault(path, List.of());
    }

    public Build carrying(List<Belonging> newThings, Purse newPurse) {
        return new Build(
                species, background, scores, levels, picks, newThings, newPurse, traits, adjustments, biography);
    }
}
