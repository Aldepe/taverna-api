package io.github.aldepe.taverna.rulebook;

import java.util.Objects;
import java.util.Optional;

/** Something that is rolled: some dice, what is added to them, and what the result is for. */
public record RollRule(Optional<DiceRule> dice, Optional<Amount> plus, Optional<Ability> ability, Purpose purpose) {

    public enum Purpose {
        DAMAGE,
        HEAL,
        /** Points that are lost before the others. */
        TEMPORARY,
        /** It is added to another roll, or only the number matters. */
        CHECK
    }

    public RollRule {
        Objects.requireNonNull(dice, "dice");
        Objects.requireNonNull(plus, "plus");
        Objects.requireNonNull(ability, "ability");
        Objects.requireNonNull(purpose, "purpose");
    }

    /** All that is added to the dice. */
    public int bonusIn(Scale scale) {
        return plus.map(it -> it.wholeIn(scale)).orElse(0)
                + ability.map(scale::modifier).orElse(0);
    }
}
