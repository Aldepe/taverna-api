package io.github.aldepe.taverna.rulebook;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

/** What is rolled for a spell: its attack, or the saving throw against it, and its dice. */
public record SpellDeed(
        Optional<Attack> attack, Optional<Ability> save, boolean half, List<SpellRoll> rolls, boolean stronger) {

    public enum Attack {
        MELEE,
        RANGED
    }

    /**
     * The dice, with what each better slot adds to them: once for each level, or for every two. The type is the one of the
     * damage, in words.
     */
    public record SpellRoll(
            String dice, boolean ability, String type, RollRule.Purpose purpose, String higher, int every) {
        public SpellRoll {
            Objects.requireNonNull(dice, "dice");
            Objects.requireNonNull(type, "type");
            Objects.requireNonNull(purpose, "purpose");
            Objects.requireNonNull(higher, "higher");
        }
    }

    public SpellDeed {
        Objects.requireNonNull(attack, "attack");
        Objects.requireNonNull(save, "save");
        rolls = List.copyOf(rolls);
    }
}
