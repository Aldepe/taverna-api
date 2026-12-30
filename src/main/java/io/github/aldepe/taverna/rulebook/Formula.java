package io.github.aldepe.taverna.rulebook;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

/** Some dice and a number: "2d6+3", "d20", or "2d20kh1-1", which keeps only the highest one. */
public record Formula(List<Dice> dice, int bonus) {

    private static final int MOST_TERMS = 12;
    private static final int MOST_DICE = 200;
    /** The half, because a critical hit has twice as many. */
    private static final int MOST_WRITTEN = MOST_DICE / 2;

    private static final int MOST_SIDES = 1000;
    private static final int BIGGEST_BONUS = 100_000;
    private static final int LONGEST = 200;

    private static final Pattern WHOLE = Pattern.compile(
            "[+-]?(?:\\d{0,3}d\\d{1,4}(?:[kd][hl]\\d{0,3})?|\\d{1,6})(?:[+-](?:\\d{0,3}d\\d{1,4}(?:[kd][hl]\\d{0,3})?|\\d{1,6}))*");
    private static final Pattern TERM =
            Pattern.compile("([+-]?)(?:(\\d{0,3})d(\\d{1,4})(?:([kd])([hl])(\\d{0,3}))?|(\\d{1,6}))");

    /** Some equal ones. The best or the worst of them count, or all of them, and they can be taken away. */
    public record Dice(int count, int sides, int kept, boolean best, boolean minus) {

        public Dice {
            if (count < 1 || count > MOST_DICE || sides < 2 || sides > MOST_SIDES || kept < 1 || kept > count) {
                throw new IllegalArgumentException("Nobody has such dice");
            }
        }

        public static Dice of(int count, int sides) {
            return new Dice(count, sides, count, true, false);
        }

        private boolean canGoWith(Dice other) {
            return sides == other.sides && !minus && !other.minus && kept == count && other.kept == other.count;
        }

        private String text() {
            return count + "d" + sides + (kept < count ? (best ? "kh" : "kl") + kept : "");
        }
    }

    public Formula {
        dice = List.copyOf(dice);
        if (dice.size() > MOST_TERMS
                || dice.stream().mapToInt(Dice::count).sum() > MOST_DICE
                || Math.abs(bonus) > BIGGEST_BONUS) {
            throw new IllegalArgumentException("That is too much for a table");
        }
    }

    /** Empty when it is not a formula, or when it has more dice than anybody could throw. */
    public static Optional<Formula> parse(String text) {
        if (text.length() > LONGEST) {
            return Optional.empty();
        }
        var clean =
                text.toLowerCase(java.util.Locale.ROOT).replaceAll("\\s", "").replace('−', '-');
        if (!WHOLE.matcher(clean).matches()) {
            return Optional.empty();
        }
        var dice = new ArrayList<Dice>();
        var bonus = 0;
        var terms = TERM.matcher(clean);
        try {
            while (terms.find()) {
                var minus = terms.group(1).equals("-");
                if (terms.group(7) != null) {
                    var number = Integer.parseInt(terms.group(7));
                    bonus += minus ? -number : number;
                } else {
                    dice.add(toDice(terms, minus));
                }
            }
            return Optional.of(new Formula(dice, bonus))
                    .filter(it -> it.dice().stream().mapToInt(Dice::count).sum() <= MOST_WRITTEN);
        } catch (IllegalArgumentException tooMuch) {
            return Optional.empty();
        }
    }

    private static Dice toDice(java.util.regex.Matcher term, boolean minus) {
        var count = number(term.group(2));
        var sides = Integer.parseInt(term.group(3));
        if (term.group(4) == null) {
            return new Dice(count, sides, count, true, minus);
        }
        var some = number(term.group(6));
        var isHigh = term.group(5).equals("h");
        // To drop the lowest one is the same as to keep the others.
        return term.group(4).equals("k")
                ? new Dice(count, sides, some, isHigh, minus)
                : new Dice(count, sides, count - some, !isHigh, minus);
    }

    private static int number(String digits) {
        return digits.isEmpty() ? 1 : Integer.parseInt(digits);
    }

    /** The die of twenty of almost everything, or two of them with an advantage or a disadvantage. */
    public static Formula d20(Edge edge, int bonus) {
        var dice = edge == Edge.NONE ? Dice.of(1, 20) : new Dice(2, 20, 1, edge == Edge.ADVANTAGE, false);
        return new Formula(List.of(dice), bonus);
    }

    public Formula plus(int more) {
        return new Formula(dice, bonus + more);
    }

    /** The same dice several times, as in a cantrip that grows. The number does not change. */
    public Formula times(int times) {
        return times == 1
                ? this
                : new Formula(
                        dice.stream()
                                .map(it -> new Dice(
                                        it.count() * times, it.sides(), it.kept() * times, it.best(), it.minus()))
                                .toList(),
                        bonus);
    }

    /** With some more. Equal ones go together: 8d6 and 1d6 are 9d6. */
    public Formula and(Formula more) {
        var all = new ArrayList<>(dice);
        for (var some : more.dice) {
            var same = IntStream.range(0, all.size())
                    .filter(i -> all.get(i).canGoWith(some))
                    .findFirst();
            if (same.isPresent()) {
                var before = all.get(same.getAsInt());
                all.set(same.getAsInt(), Dice.of(before.count() + some.count(), some.sides()));
            } else {
                all.add(some);
            }
        }
        return new Formula(all, bonus + more.bonus);
    }

    /** A critical hit has twice the dice, and the number is the same. */
    public Formula critical() {
        return times(2);
    }

    /** What the dice can add up to, without the number. */
    public int least() {
        return dice.stream()
                .mapToInt(it -> it.minus() ? -it.kept() * it.sides() : it.kept())
                .sum();
    }

    public int most() {
        return dice.stream()
                .mapToInt(it -> it.minus() ? -it.kept() : it.kept() * it.sides())
                .sum();
    }

    /** As people write it: "2d6+3". */
    public String text() {
        var all = dice.stream().map(it -> (it.minus() ? "-" : "+") + it.text()).collect(Collectors.joining());
        var whole = all + (bonus == 0 && !dice.isEmpty() ? "" : (bonus < 0 ? "" : "+") + bonus);
        return whole.startsWith("+") ? whole.substring(1) : whole;
    }

    @Override
    public String toString() {
        return text();
    }
}
