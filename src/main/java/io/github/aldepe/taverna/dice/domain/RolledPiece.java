package io.github.aldepe.taverna.dice.domain;

import io.github.aldepe.taverna.rulebook.Formula;
import io.github.aldepe.taverna.shared.RefusedException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.function.IntUnaryOperator;
import java.util.stream.IntStream;

/**
 * Some dice after rolling them. The sum is only what they say, without the number of the formula. With real dice there
 * is the sum and nothing else, except for a die of twenty, which is only one.
 */
public record RolledPiece(String type, Formula formula, List<Die> dice, int sum) {

    private static final int TWENTY = 20;

    public RolledPiece {
        Objects.requireNonNull(type, "type");
        Objects.requireNonNull(formula, "formula");
        dice = List.copyOf(dice);
    }

    /** The random one says a number from 1 to the sides that it is given. */
    public static RolledPiece rolled(String type, Formula formula, IntUnaryOperator random) {
        var dice = formula.dice().stream()
                .flatMap(some -> roll(some, random).stream())
                .toList();
        return new RolledPiece(
                type, formula, dice, dice.stream().mapToInt(Die::worth).sum());
    }

    private static List<Die> roll(Formula.Dice some, IntUnaryOperator random) {
        var values = IntStream.range(0, some.count())
                .map(i -> random.applyAsInt(some.sides()))
                .toArray();
        var order = Comparator.<Integer>comparingInt(i -> values[i]);
        var kept = IntStream.range(0, some.count())
                .boxed()
                .sorted(some.best() ? order.reversed() : order)
                .limit(some.kept())
                .toList();
        var dice = new ArrayList<Die>();
        for (var i = 0; i < values.length; i++) {
            dice.add(new Die(some.sides(), values[i], kept.contains(i), some.minus()));
        }
        return dice;
    }

    public static RolledPiece byHand(String type, Formula formula, int sum) {
        if (sum < formula.least() || sum > formula.most()) {
            throw new RefusedException(DiceProblem.BY_HAND_NOT_VALID);
        }
        var dice = isATwenty(formula) ? List.of(new Die(TWENTY, sum, true, false)) : List.<Die>of();
        return new RolledPiece(type, formula, dice, sum);
    }

    /** Only one of them counts, although there can be two on the table. */
    private static boolean isATwenty(Formula formula) {
        return formula.dice().size() == 1
                && formula.dice().getFirst().sides() == TWENTY
                && formula.dice().getFirst().kept() == 1
                && !formula.dice().getFirst().minus();
    }

    Optional<Integer> natural() {
        return isATwenty(formula)
                ? dice.stream().filter(Die::kept).map(Die::value).findFirst()
                : Optional.empty();
    }

    public int total() {
        return sum + formula.bonus();
    }
}
