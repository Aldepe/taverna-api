package io.github.aldepe.taverna.rulebook;

import java.util.List;
import java.util.regex.Pattern;

/** How much of something. It can grow with the level, or depend on an ability. */
public sealed interface Amount {

    /** The speed goes in metres, and some of them are halves. */
    record Fixed(double value) implements Amount {}

    /** The one of the table of the class. */
    record OfColumn(String column) implements Amount {}

    record OfAbility(Ability ability, int least) implements Amount {}

    record OfProficiency() implements Amount {}

    record PerLevel(int times) implements Amount {}

    /** From each of these levels, this much. */
    record Steps(List<Step> steps) implements Amount {
        public Steps {
            steps = List.copyOf(steps);
        }
    }

    record Step(int level, double value) {}

    Amount ONE = new Fixed(1);

    default double in(Scale scale) {
        return switch (this) {
            case Fixed(var value) -> value;
            case OfColumn(var column) -> number(scale.column(column));
            case OfAbility(var ability, var least) -> Math.max(least, scale.modifier(ability));
            case OfProficiency() -> scale.proficiency();
            case PerLevel(var times) -> (double) times * scale.level();
            case Steps(var steps) ->
                steps.stream()
                        .filter(step -> step.level() <= scale.level())
                        .mapToDouble(Step::value)
                        .reduce(0, (before, last) -> last);
        };
    }

    default int wholeIn(Scale scale) {
        return (int) in(scale);
    }

    /** From "+4,5 m". What is not a number is nothing. */
    private static double number(String text) {
        return Pattern.compile("\\d+(?:,\\d+)?")
                .matcher(text)
                .results()
                .findFirst()
                .map(found -> Double.parseDouble(found.group().replace(',', '.')))
                .orElse(0.0);
    }
}
