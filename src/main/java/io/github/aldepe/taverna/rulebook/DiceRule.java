package io.github.aldepe.taverna.rulebook;

import java.util.List;

/** Which dice are rolled for something, such as "2d8". Some of them grow with the level. */
public sealed interface DiceRule {

    record Always(String dice) implements DiceRule {}

    record OfColumn(String column) implements DiceRule {}

    record Steps(List<Step> steps) implements DiceRule {
        public Steps {
            steps = List.copyOf(steps);
        }
    }

    record Step(int level, String dice) {}

    record Several(Amount count, int sides) implements DiceRule {}

    /** Empty when it does not have any yet. */
    default String in(Scale scale) {
        return switch (this) {
            case Always(var dice) -> dice;
            case OfColumn(var column) -> withNumber(scale.column(column));
            case Steps(var steps) ->
                steps.stream()
                        .filter(step -> step.level() <= scale.level())
                        .map(Step::dice)
                        .reduce("", (before, last) -> last);
            case Several(var count, var sides) -> {
                var many = count.wholeIn(scale);
                yield many > 0 ? many + "d" + sides : "";
            }
        };
    }

    /** The table of the bard says "d6". */
    private static String withNumber(String dice) {
        return dice.startsWith("d") ? "1" + dice : dice;
    }
}
