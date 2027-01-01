package io.github.aldepe.taverna.heroes.domain;

import io.github.aldepe.taverna.rulebook.Ability;
import io.github.aldepe.taverna.rulebook.Change.Degree;
import io.github.aldepe.taverna.rulebook.Change.Grade;
import io.github.aldepe.taverna.rulebook.Change.Sense;
import io.github.aldepe.taverna.rulebook.Change.Way;
import io.github.aldepe.taverna.rulebook.Choice.Of;
import io.github.aldepe.taverna.rulebook.Choice.SpellRange;
import io.github.aldepe.taverna.rulebook.Edge;
import io.github.aldepe.taverna.rulebook.FeatCategory;
import io.github.aldepe.taverna.rulebook.Rest;
import io.github.aldepe.taverna.rulebook.RollRule.Purpose;
import io.github.aldepe.taverna.rulebook.Skill;
import io.github.aldepe.taverna.rulebook.Species.HeroSize;
import io.github.aldepe.taverna.rulebook.SpellCard;
import io.github.aldepe.taverna.rulebook.Weapon.Property;
import io.github.aldepe.taverna.shared.EntryId;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/** The whole sheet of a character, worked out from what has been chosen. */
public record Reckoning(
        int level,
        List<ClassLevels> classes,
        String species,
        String background,
        HeroSize size,
        Reckoned proficiency,
        Map<Ability, Score> scores,
        Map<Ability, Check> saves,
        Map<Skill, Check> skills,
        Body body,
        Training training,
        Fight fight,
        List<Resource> resources,
        Magic magic,
        List<Feature> features,
        List<Decision> decisions,
        Load load,
        Optional<Shapeshifting> shapeshifting) {

    /** How much of each class, and of which subclass. The die is the one of its hit points. */
    public record ClassLevels(EntryId heroClass, String name, int level, int die, String subclass) {}

    /** The check is for when they try something that is not any of the skills. */
    public record Score(Reckoned score, int modifier, Check check) {}

    /** Something that is rolled with a die of twenty. Without a grade, they are not good at it. */
    public record Check(Reckoned bonus, Optional<Grade> grade, Edge edge) {}

    /** What they are like on the outside. The speed is in metres, and in words it has the other ways of moving too. */
    public record Body(
            Reckoned armorClass,
            Reckoned hitPoints,
            Map<Integer, Integer> hitDice,
            Check initiative,
            Reckoned speed,
            Map<Way, Double> moves,
            String speedInWords,
            Reckoned passivePerception,
            Map<Sense, Double> senses,
            Map<Degree, Set<String>> defences,
            Edge againstDeath,
            boolean inspiredByRest) {

        /** In metres and without any light. Whoever feels the ground tremble does not see. */
        public double sightInTheDark() {
            return senses.entrySet().stream()
                    .filter(it -> it.getKey() != Sense.TREMORSENSE)
                    .mapToDouble(Map.Entry::getValue)
                    .max()
                    .orElse(0);
        }
    }

    /** The weapons and the armour are kinds of them, and the rest is in words. */
    public record Training(Set<String> weapons, Set<String> armor, Set<String> tools, Set<String> languages) {}

    /** With each action to attack, they can do it this many times, and from this number of the die it is a critical hit. */
    public record Fight(int times, int criticalFrom, List<Attack> attacks, List<Extra> extras) {}

    /**
     * A weapon in their hands, or only the hands. The dice can be only a number. The mastery is empty when they do not
     * know how to use it.
     */
    public record Attack(
            String key,
            String name,
            boolean inUse,
            boolean ranged,
            String range,
            Set<Property> properties,
            String mastery,
            Reckoned hit,
            String dice,
            String withTwoHands,
            Reckoned damage,
            String type) {}

    /** Something that can be added to a roll, or that is rolled by itself. */
    public record Extra(String name, Rolled roll) {}

    public record Rolled(String dice, int bonus, Purpose purpose) {}

    /** What can only be done a few times. When it is a spell, it says which one. */
    public record Resource(
            String key,
            String name,
            int most,
            Rest comeback,
            int shortly,
            boolean pool,
            Optional<Rolled> roll,
            Optional<EntryId> spell) {}

    /** The slots go by the level of the spells. The ones of a pact are apart, because they come back sooner. */
    public record Magic(List<Caster> casters, List<Integer> slots, Optional<Pact> pact, List<KnownSpell> spells) {

        public int slotsOf(int spellLevel) {
            return spellLevel < 1 || spellLevel > slots.size() ? 0 : slots.get(spellLevel - 1);
        }

        /** The level of the best one that they have, although it is spent. */
        public int bestSlot() {
            return Math.max(slots.size(), pact.map(Pact::level).orElse(0));
        }
    }

    public record Pact(int level, int slots) {}

    public record Caster(String key, String name, Ability ability, Reckoned difficulty, Reckoned attack, int best) {}

    public enum Readiness {
        CANTRIP,
        /** Without having to prepare it. */
        ALWAYS,
        PREPARED,
        /** It is in the book, and nobody has prepared it. */
        BOOK
    }

    /**
     * A spell that they can cast, or that they have in their book. The free one is the resource that pays for it without a
     * slot. The bonus is for the damage of a cantrip.
     */
    public record KnownSpell(
            String key,
            SpellCard card,
            String from,
            Readiness readiness,
            Ability ability,
            int attack,
            int difficulty,
            int modifier,
            int bonus,
            Optional<String> free,
            boolean atWill) {}

    /** One of the things that they have or can do. The text is in the catalogue, in the entry that gives it. */
    public record Feature(
            String source, Source.SourceKind kind, Optional<EntryId> entry, String key, String name, int level) {}

    /** Something to choose, with what has been picked until now. The options only have their names here. */
    public record Decision(
            String path,
            String source,
            Source.SourceKind kind,
            Optional<EntryId> entry,
            String trait,
            Of of,
            int amount,
            List<String> which,
            Optional<FeatCategory> category,
            Optional<SpellRange> spells,
            Optional<Double> upTo,
            int most,
            List<OptionName> options,
            List<String> picked) {}

    public record OptionName(String key, String name) {}

    /** What it costs them to turn into an animal, the points that they get for it and the ones that they know. */
    public record Shapeshifting(String resource, int temporary, double upTo, List<EntryId> known) {}

    /** In kilos. */
    public record Load(double carried, double most, int attuned) {}

    public Reckoning {
        classes = List.copyOf(classes);
        scores = Map.copyOf(scores);
        saves = Map.copyOf(saves);
        skills = Map.copyOf(skills);
        resources = List.copyOf(resources);
        features = List.copyOf(features);
        decisions = List.copyOf(decisions);
    }

    /** What is rolled for a spell with a slot of this level, or nothing. */
    public List<Damage.Dice> diceOf(KnownSpell spell, int slot) {
        return spell.card().deed().isEmpty() ? List.of() : Damage.of(spell, slot, level);
    }

    public Optional<KnownSpell> spell(String key) {
        return magic.spells().stream().filter(each -> each.key().equals(key)).findFirst();
    }

    public Optional<Attack> attack(String key) {
        return fight.attacks().stream().filter(each -> each.key().equals(key)).findFirst();
    }

    public int modifierOf(Ability ability) {
        return scores.get(ability).modifier();
    }

    public Optional<Resource> resource(String key) {
        return resources.stream().filter(each -> each.key().equals(key)).findFirst();
    }
}
