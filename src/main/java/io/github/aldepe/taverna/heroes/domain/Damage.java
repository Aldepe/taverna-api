package io.github.aldepe.taverna.heroes.domain;

import io.github.aldepe.taverna.heroes.domain.Reckoning.Attack;
import io.github.aldepe.taverna.heroes.domain.Reckoning.KnownSpell;
import io.github.aldepe.taverna.heroes.domain.Reckoning.Rolled;
import io.github.aldepe.taverna.rulebook.Formula;
import io.github.aldepe.taverna.rulebook.RollRule.Purpose;
import io.github.aldepe.taverna.rulebook.SpellDeed;
import io.github.aldepe.taverna.rulebook.SpellDeed.SpellRoll;
import io.github.aldepe.taverna.shared.RefusedException;
import java.util.List;
import java.util.stream.IntStream;

/** Which dice have to be thrown after hitting somebody, or for what a spell or a feature does. */
public final class Damage {

    /** Some of them, and what they are. The type is the one of the damage, or the name of the feature that adds them. */
    public record Dice(String type, Formula formula, Purpose purpose) {}

    /** From these levels of a character, a cantrip has its dice once more. */
    private static final List<Integer> STRONGER = List.of(5, 11, 17);

    /** There are no better slots. */
    private static final int BEST_SLOT = 9;

    private Damage() {}

    public static Dice of(Attack attack, boolean twoHands) {
        var dice = twoHands && !attack.withTwoHands().isEmpty() ? attack.withTwoHands() : attack.dice();
        return new Dice(attack.type(), parse(dice).plus(attack.damage().whole()), Purpose.DAMAGE);
    }

    /** Empty dice are only a number, as the one of a rage. */
    public static Dice of(String name, Rolled roll) {
        var dice = roll.dice().isEmpty() ? parse("0") : parse(roll.dice());
        return new Dice(name, dice.plus(roll.bonus()), roll.purpose());
    }

    /** With a better slot, some spells do more. A cantrip only grows with the character. */
    public static List<Dice> of(KnownSpell spell, int slot, int characterLevel) {
        var card = spell.card();
        var deed = card.deed().orElseThrow(() -> new RefusedException(HeroProblem.CANNOT_ROLL_THAT));
        var rolls = deed.rolls();
        return IntStream.range(0, rolls.size())
                .mapToObj(i -> new Dice(
                        rolls.get(i).type(),
                        formulaOf(spell, deed, rolls.get(i), i == 0, slot, characterLevel),
                        rolls.get(i).purpose()))
                .toList();
    }

    private static Formula formulaOf(
            KnownSpell spell, SpellDeed deed, SpellRoll roll, boolean isFirst, int slot, int characterLevel) {
        var card = spell.card();
        var dice = parse(roll.dice()).times(deed.stronger() ? timesAt(characterLevel) : 1);
        var better = (Math.clamp(slot, card.level(), BEST_SLOT) - card.level()) / Math.max(1, roll.every());
        var whole = better > 0 && !roll.higher().isEmpty()
                ? dice.and(parse(roll.higher()).times(better))
                : dice;
        return whole.plus((roll.ability() ? spell.modifier() : 0) + (isFirst ? spell.bonus() : 0));
    }

    private static int timesAt(int characterLevel) {
        return 1
                + (int) STRONGER.stream()
                        .filter(level -> level <= characterLevel)
                        .count();
    }

    private static Formula parse(String dice) {
        return Formula.parse(dice).orElseThrow(() -> new RefusedException(HeroProblem.CANNOT_ROLL_THAT));
    }
}
