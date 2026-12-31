package io.github.aldepe.taverna.heroes.domain;

import io.github.aldepe.taverna.heroes.domain.Damage.Dice;
import io.github.aldepe.taverna.heroes.domain.Reckoning.Check;
import io.github.aldepe.taverna.heroes.domain.Reckoning.Extra;
import io.github.aldepe.taverna.heroes.domain.Reckoning.KnownSpell;
import io.github.aldepe.taverna.heroes.domain.Reckoning.Rolled;
import io.github.aldepe.taverna.rulebook.Ability;
import io.github.aldepe.taverna.rulebook.Edge;
import io.github.aldepe.taverna.rulebook.Formula;
import io.github.aldepe.taverna.rulebook.RollKind;
import io.github.aldepe.taverna.rulebook.RollRule.Purpose;
import io.github.aldepe.taverna.rulebook.Skill;
import io.github.aldepe.taverna.rulebook.SpellDeed;
import io.github.aldepe.taverna.shared.RefusedException;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;

/**
 * What is going to be rolled, with the numbers that come out of the sheet. The key is one of the words of the rules, and the
 * label is the name of a weapon, of a spell or of a feature. If somebody has to resist it, here is what they need.
 */
public record Toss(
        RollKind kind,
        String key,
        String label,
        List<Dice> dice,
        Edge edge,
        int criticalFrom,
        Optional<Difficulty> against) {

    private static final int NATURAL = 20;

    public record Difficulty(Ability save, int number, boolean half) {}

    public Toss {
        dice = List.copyOf(dice);
    }

    /** One of the ones with a die of twenty. The bonus is whatever the player adds this time. */
    public static Toss check(Reckoning sheet, RollKind kind, String key, Edge edge, int bonus) {
        var check = checkOf(sheet, kind, key);
        return d20(kind, key, "", check.bonus().whole() + bonus, edge.and(check.edge()), NATURAL);
    }

    private static Check checkOf(Reckoning sheet, RollKind kind, String key) {
        return switch (kind) {
            case ABILITY -> sheet.scores().get(named(Ability.values(), key)).check();
            case SAVE -> sheet.saves().get(named(Ability.values(), key));
            case SKILL -> sheet.skills().get(named(Skill.values(), key));
            case INITIATIVE -> sheet.body().initiative();
            case DEATH ->
                new Check(Reckoned.of(List.of()), Optional.empty(), sheet.body().againstDeath());
            default -> throw new RefusedException(HeroProblem.CANNOT_ROLL_THAT);
        };
    }

    private static <E extends Enum<E>> E named(E[] values, String name) {
        return Gathering.named(values, name).orElseThrow(() -> new RefusedException(HeroProblem.CANNOT_ROLL_THAT));
    }

    private static Toss d20(RollKind kind, String key, String label, int bonus, Edge edge, int criticalFrom) {
        return new Toss(
                kind,
                key,
                label,
                List.of(new Dice("", Formula.d20(edge, bonus), Purpose.CHECK)),
                edge,
                criticalFrom,
                Optional.empty());
    }

    /** With a weapon, with the hands or with a spell. */
    public static Toss attack(Reckoning sheet, String key, Edge edge, int bonus) {
        var weapon = sheet.attack(key)
                .map(it -> d20(
                        RollKind.ATTACK,
                        "",
                        it.name(),
                        it.hit().whole() + bonus,
                        edge,
                        sheet.fight().criticalFrom()));
        return weapon.orElseGet(() -> {
            var spell = spell(sheet, key);
            return d20(RollKind.ATTACK, "", spell.card().name(), spell.attack() + bonus, edge, NATURAL);
        });
    }

    private static KnownSpell spell(Reckoning sheet, String key) {
        return sheet.spell(key).orElseThrow(() -> new RefusedException(HeroProblem.CANNOT_ROLL_THAT));
    }

    /** The extras are features that can be added to it, by their names. A critical hit has twice the dice of everything. */
    public static Toss damage(
            Reckoning sheet, String key, boolean twoHands, int slot, List<String> extras, boolean critical, int bonus) {
        var weapon = sheet.attack(key);
        var more =
                extras.stream().map(name -> Damage.of(name, extra(sheet, name).roll()));
        if (weapon.isPresent()) {
            var dice = Stream.concat(Stream.of(Damage.of(weapon.get(), twoHands)), more)
                    .toList();
            return hurting(RollKind.DAMAGE, weapon.get().name(), dice, critical, bonus, Optional.empty());
        }
        var spell = spell(sheet, key);
        // Whatever the page says, nobody has paid with a slot that they do not have.
        var least = spell.card().level();
        var paid = Math.clamp(slot, least, Math.max(least, sheet.magic().bestSlot()));
        var dice = Stream.concat(Damage.of(spell, paid, sheet.level()).stream(), more)
                .toList();
        if (dice.isEmpty()) {
            throw new RefusedException(HeroProblem.CANNOT_ROLL_THAT);
        }
        return hurting(kindOf(dice.getFirst().purpose()), spell.card().name(), dice, critical, bonus, resisting(spell));
    }

    private static Extra extra(Reckoning sheet, String name) {
        return sheet.fight().extras().stream()
                .filter(it -> it.name().equals(name))
                .findFirst()
                .orElseThrow(() -> new RefusedException(HeroProblem.CANNOT_ROLL_THAT));
    }

    private static Optional<Difficulty> resisting(KnownSpell spell) {
        return spell.card()
                .deed()
                .flatMap(deed -> deed.save().map(save -> new Difficulty(save, spell.difficulty(), deed.half())));
    }

    private static Toss hurting(
            RollKind kind, String label, List<Dice> dice, boolean critical, int bonus, Optional<Difficulty> against) {
        var first = dice.getFirst();
        var all = Stream.concat(
                        Stream.of(new Dice(first.type(), first.formula().plus(bonus), first.purpose())),
                        dice.stream().skip(1))
                .map(it -> critical ? new Dice(it.type(), it.formula().critical(), it.purpose()) : it)
                .toList();
        return new Toss(kind, "", label, all, Edge.NONE, NATURAL, against);
    }

    /** What a feature says that has to be rolled, whether it runs out or not. */
    public static Toss feature(Reckoning sheet, String name, int bonus) {
        Rolled roll = sheet.resource(name)
                .flatMap(Reckoning.Resource::roll)
                .orElseGet(() -> extra(sheet, name).roll());
        return hurting(kindOf(roll.purpose()), name, List.of(Damage.of("", roll)), false, bonus, Optional.empty());
    }

    /** What somebody gets back when they rest: one of their dice and their constitution. */
    public static Toss hitDie(Reckoning sheet, int sides) {
        if (!sheet.body().hitDice().containsKey(sides)) {
            throw new RefusedException(HeroProblem.CANNOT_ROLL_THAT);
        }
        var die = new Formula(List.of(Formula.Dice.of(1, sides)), sheet.modifierOf(Ability.CONSTITUTION));
        return new Toss(
                RollKind.HIT_DIE,
                "",
                "",
                List.of(new Dice("", die, Purpose.HEAL)),
                Edge.NONE,
                NATURAL,
                Optional.empty());
    }

    /** Refuses what is in no sheet. */
    public static void mustExist(RollKind kind, String key) {
        switch (kind) {
            case ABILITY, SAVE -> named(Ability.values(), key);
            case SKILL -> named(Skill.values(), key);
            default -> throw new RefusedException(HeroProblem.CANNOT_ROLL_THAT);
        }
    }

    public static boolean needsAnAttack(KnownSpell spell) {
        return spell.card().deed().flatMap(SpellDeed::attack).isPresent();
    }

    public static boolean hasSomethingToRoll(KnownSpell spell) {
        return spell.card().deed().filter(deed -> !deed.rolls().isEmpty()).isPresent();
    }

    private static RollKind kindOf(Purpose purpose) {
        return switch (purpose) {
            case DAMAGE -> RollKind.DAMAGE;
            case HEAL -> RollKind.HEALING;
            case TEMPORARY -> RollKind.TEMPORARY;
            case CHECK -> RollKind.EFFECT;
        };
    }
}
