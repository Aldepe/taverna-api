package io.github.aldepe.taverna.rulebook;

import io.github.aldepe.taverna.shared.EntryId;
import java.util.List;
import java.util.Optional;

/**
 * What a feature does to the numbers of whoever has it. The text says it in words, and this says it again for the
 * calculations. What depends on the moment, such as what happens during a rage, is only in the text.
 */
public sealed interface Change {

    /** From this level of the class, or of the character when it does not come from a class. */
    int level();

    enum Field {
        SAVE,
        SKILL,
        TOOL,
        WEAPON,
        ARMOR,
        LANGUAGE
    }

    enum Grade {
        /** Half of the bonus, for what somebody is not good at. */
        HALF,
        PROFICIENT,
        /** Twice the bonus. */
        EXPERT
    }

    /** Without anything in particular, it is all of them. */
    record Proficiency(int level, Field field, List<String> which, Grade grade) implements Change {
        public Proficiency {
            which = List.copyOf(which);
        }
    }

    enum Target {
        ARMOR_CLASS,
        HIT_POINTS,
        SPEED,
        INITIATIVE,
        SAVE,
        SKILL,
        WEAPON_ATTACK,
        RANGED_ATTACK,
        WEAPON_DAMAGE,
        SPELL_ATTACK,
        SPELL_DIFFICULTY,
        CANTRIP_DAMAGE
    }

    enum When {
        ALWAYS,
        /** With some armour on. */
        ARMORED,
        /** Without any armour, and without a shield. */
        UNARMORED,
        NO_HEAVY_ARMOR
    }

    record Bonus(int level, Target target, Amount amount, When when, List<String> which) implements Change {
        public Bonus {
            which = List.copyOf(which);
        }
    }

    /** Without any armour, the armour class is 10, the dexterity and these. */
    record Unarmored(int level, List<Ability> abilities, boolean shield) implements Change {
        public Unarmored {
            abilities = List.copyOf(abilities);
        }
    }

    record Raise(int level, Ability ability, int by, int most) implements Change {}

    /** A score that is already better stays as it is. */
    record AtLeast(int level, Ability ability, int score) implements Change {}

    enum Degree {
        VULNERABILITY,
        RESISTANCE,
        IMMUNITY
    }

    /** Against some kinds of damage, or against some states. They are words, because they are only read. */
    record Defence(int level, Degree degree, List<String> against) implements Change {
        public Defence {
            against = List.copyOf(against);
        }
    }

    enum Sense {
        DARKVISION,
        BLINDSIGHT,
        TREMORSENSE,
        TRUESIGHT
    }

    record Senses(int level, Sense sense, double metres) implements Change {}

    enum Way {
        CLIMB,
        SWIM,
        FLY,
        BURROW
    }

    /** Without metres, as fast as on foot. */
    record Moves(int level, Way way, Optional<Double> metres) implements Change {}

    /**
     * What can only be done a few times, and when it comes back. With a short rest, all of it or only some. A pool is
     * spent by points and not one by one. Another one with the same name takes its place.
     */
    record Uses(
            int level, String name, Amount amount, Rest comeback, int shortly, boolean pool, Optional<RollRule> roll)
            implements Change {}

    /** A spell that is always prepared. */
    record Grants(int level, EntryId spell, Optional<Free> free) implements Change {}

    /** With each action to attack. They do not add up. */
    record Attacks(int level, int times) implements Change {}

    /** Which numbers of the die of twenty are a critical hit. */
    record Critical(int level, int from) implements Change {}

    /** Something else to roll, usually on top of the damage of an attack. */
    record Extra(int level, String name, RollRule roll) implements Change {}

    enum On {
        INITIATIVE,
        SAVE,
        SKILL,
        ABILITY,
        /** The ones against death. */
        DEATH
    }

    record Edge(int level, On on, List<String> which) implements Change {
        public Edge {
            which = List.copyOf(which);
        }
    }

    /** The hands as a weapon, with the dexterity if it is better. */
    record Unarmed(int level, DiceRule dice) implements Change {}

    record Carries(int level, int times) implements Change {}

    /** A long rest gives heroic inspiration. */
    record Inspires(int level) implements Change {}
}
