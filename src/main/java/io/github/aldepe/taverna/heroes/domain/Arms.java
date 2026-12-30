package io.github.aldepe.taverna.heroes.domain;

import io.github.aldepe.taverna.heroes.domain.Reckoned.Share;
import io.github.aldepe.taverna.heroes.domain.Reckoned.ShareOf;
import io.github.aldepe.taverna.heroes.domain.Reckoner.LiveOf;
import io.github.aldepe.taverna.heroes.domain.Reckoning.Attack;
import io.github.aldepe.taverna.heroes.domain.Reckoning.Extra;
import io.github.aldepe.taverna.heroes.domain.Reckoning.Fight;
import io.github.aldepe.taverna.heroes.domain.Reckoning.Rolled;
import io.github.aldepe.taverna.rulebook.Ability;
import io.github.aldepe.taverna.rulebook.Beast;
import io.github.aldepe.taverna.rulebook.Change;
import io.github.aldepe.taverna.rulebook.Change.Target;
import io.github.aldepe.taverna.rulebook.DiceRule;
import io.github.aldepe.taverna.rulebook.RollRule;
import io.github.aldepe.taverna.rulebook.Scale;
import io.github.aldepe.taverna.rulebook.ThingCard;
import io.github.aldepe.taverna.rulebook.Weapon;
import io.github.aldepe.taverna.rulebook.Weapon.Property;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/** What a character can attack with, and how well they do it. */
final class Arms {

    static final String HANDS = "hands";
    private static final String BEAST = "beast/";

    private static final int NATURAL = 20;
    private static final String BLUNT = "contundente";
    private static final Pattern DICE = Pattern.compile("(\\d+)d(\\d+)");

    private final Reckoner reckoner;
    private final Set<String> training;

    Arms(Reckoner reckoner) {
        this.reckoner = reckoner;
        this.training = trainingOf(reckoner);
    }

    private static Set<String> trainingOf(Reckoner reckoner) {
        var some = new java.util.HashSet<>(reckoner.all().weapons);
        reckoner.changes(Change.Proficiency.class)
                .map(LiveOf::change)
                .filter(change -> change.field() == Change.Field.WEAPON)
                .forEach(change -> some.addAll(change.which()));
        return some;
    }

    Fight fight() {
        return new Fight(
                reckoner.changes(Change.Attacks.class)
                        .mapToInt(live -> live.change().times())
                        .max()
                        .orElse(1),
                reckoner.changes(Change.Critical.class)
                        .mapToInt(live -> live.change().from())
                        .min()
                        .orElse(NATURAL),
                attacks(),
                reckoner.changes(Change.Extra.class)
                        .map(live -> new Extra(
                                live.change().name(), rolled(live.change().roll(), reckoner.scaleOf(live.source()))))
                        .toList());
    }

    static Rolled rolled(RollRule rule, Scale scale) {
        return new Rolled(rule.dice().map(dice -> dice.in(scale)).orElse(""), rule.bonusIn(scale), rule.purpose());
    }

    private List<Attack> attacks() {
        if (reckoner.book().beast().isPresent()) {
            return ofTheBeast(reckoner.book().beast().get());
        }
        var attacks = new ArrayList<Attack>();
        for (var thing : reckoner.build().things()) {
            var card = thing.kind().map(reckoner.book().things()::get);
            thing.weapon()
                    .or(() -> card.flatMap(ThingCard::weapon))
                    .ifPresent(weapon -> attacks.add(attackWith(thing, weapon)));
        }
        attacks.sort((one, other) -> Boolean.compare(other.inUse(), one.inUse()));
        attacks.add(withTheHands());
        return attacks;
    }

    /** While they are an animal, they bite as it does. */
    private static List<Attack> ofTheBeast(Beast beast) {
        var attacks = new ArrayList<Attack>();
        for (var it : beast.attacks()) {
            attacks.add(new Attack(
                    BEAST + attacks.size(),
                    it.name(),
                    true,
                    it.ranged(),
                    it.range(),
                    Set.of(),
                    "",
                    Reckoned.of(List.of(new Share(ShareOf.BEAST, beast.name(), it.hit()))),
                    it.dice(),
                    "",
                    Reckoned.of(List.of(new Share(ShareOf.BEAST, beast.name(), it.damage()))),
                    it.type()));
        }
        return attacks;
    }

    private Attack attackWith(Belonging thing, Weapon weapon) {
        var kind = thing.kind().map(Object::toString).orElse("");
        var isKnown = knows(weapon, kind);
        var dice = weapon.damage();
        var ability = thing.ability().orElseGet(() -> abilityFor(weapon));
        var martial = martialDice().filter(it -> isOfMonks(weapon) && average(it) > average(weapon.damage()));
        var magic = new Share(ShareOf.THING, thing.name(), thing.bonus());
        return new Attack(
                thing.id().toString(),
                thing.name(),
                thing.inUse(),
                weapon.ranged(),
                weapon.range(),
                weapon.properties(),
                reckoner.all().mastered.contains(kind) ? weapon.mastery() : "",
                hit(ability, isKnown, magic, weapon.ranged()),
                martial.orElse(dice),
                weapon.withTwoHands(),
                damage(ability, magic),
                weapon.type());
    }

    private boolean knows(Weapon weapon, String kind) {
        return training.stream().anyMatch(name -> switch (name) {
            case "SIMPLE" -> !weapon.martial();
            case "MARTIAL" -> weapon.martial();
            case "LIGHT_MARTIAL" -> weapon.martial() && weapon.is(Property.LIGHT);
            case "LIGHT_OR_FINESSE_MARTIAL" ->
                weapon.martial() && (weapon.is(Property.LIGHT) || weapon.is(Property.FINESSE));
            default -> name.equals(kind);
        });
    }

    private Ability abilityFor(Weapon weapon) {
        if (weapon.ranged()) {
            return Ability.DEXTERITY;
        }
        var canChoose = weapon.is(Property.FINESSE)
                || isOfMonks(weapon) && martialDice().isPresent();
        return canChoose ? better() : Ability.STRENGTH;
    }

    private Ability better() {
        return reckoner.modifier(Ability.DEXTERITY) > reckoner.modifier(Ability.STRENGTH)
                ? Ability.DEXTERITY
                : Ability.STRENGTH;
    }

    /** Those who know how to fight with their hands also know how to do it with something simple in them. */
    private static boolean isOfMonks(Weapon weapon) {
        return !weapon.ranged() && (!weapon.martial() || weapon.is(Property.LIGHT));
    }

    private Optional<String> martialDice() {
        var outfit = reckoner.outfit();
        if (outfit.armor().isPresent() || outfit.shield().isPresent()) {
            return Optional.empty();
        }
        return reckoner.changes(Change.Unarmed.class)
                .map(live -> diceOf(live.change().dice(), live.source()))
                .filter(dice -> !dice.isEmpty())
                .reduce((before, last) -> average(last) >= average(before) ? last : before);
    }

    private String diceOf(DiceRule rule, Source source) {
        return rule.in(reckoner.scaleOf(source));
    }

    private static double average(String dice) {
        return DICE.matcher(dice)
                .results()
                .mapToDouble(it -> Integer.parseInt(it.group(1)) * (Integer.parseInt(it.group(2)) + 1) / 2.0)
                .sum();
    }

    private Attack withTheHands() {
        var martial = martialDice();
        var ability = martial.isPresent() ? better() : Ability.STRENGTH;
        var nothing = new Share(ShareOf.THING, "", 0);
        return new Attack(
                HANDS,
                "",
                true,
                false,
                "",
                Set.of(),
                "",
                hit(ability, true, nothing, false),
                martial.orElse("1"),
                "",
                damage(ability, nothing),
                BLUNT);
    }

    private Reckoned hit(Ability ability, boolean isKnown, Share magic, boolean ranged) {
        return Reckoned.of(Stream.of(
                        Stream.of(reckoner.abilityShare(ability), reckoner.proficiencyShare(isKnown ? 1 : 0), magic),
                        reckoner.bonusesTo(Target.WEAPON_ATTACK, ""),
                        ranged ? reckoner.bonusesTo(Target.RANGED_ATTACK, "") : Stream.<Share>empty(),
                        Stream.of(reckoner.exhaustionShare()))
                .flatMap(it -> it)
                .toList());
    }

    private Reckoned damage(Ability ability, Share magic) {
        return Reckoned.of(Stream.concat(
                        Stream.of(reckoner.abilityShare(ability), magic), reckoner.bonusesTo(Target.WEAPON_DAMAGE, ""))
                .toList());
    }
}
