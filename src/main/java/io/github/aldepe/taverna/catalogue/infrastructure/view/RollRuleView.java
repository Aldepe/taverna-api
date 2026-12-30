package io.github.aldepe.taverna.catalogue.infrastructure.view;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonInclude.Include;
import io.github.aldepe.taverna.rulebook.Ability;
import io.github.aldepe.taverna.rulebook.RollRule;
import io.github.aldepe.taverna.rulebook.RollRule.Purpose;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema.RequiredMode;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import java.util.Optional;

@JsonInclude(Include.NON_NULL)
@Schema(description = "Something to roll")
public record RollRuleView(
        @Valid DiceRuleView dice,

        @Schema(description = "What is added to the dice") @Valid
        AmountView plus,

        @Schema(description = "And this ability too") Ability ability,

        @Schema(requiredMode = RequiredMode.REQUIRED, enumAsRef = true) @NotNull
        Purpose as) {

    static RollRuleView of(RollRule rule) {
        return new RollRuleView(
                rule.dice().map(DiceRuleView::of).orElse(null),
                rule.plus().map(AmountView::of).orElse(null),
                rule.ability().orElse(null),
                rule.purpose());
    }

    RollRule toRule() {
        return new RollRule(
                Optional.ofNullable(dice).map(DiceRuleView::toDice),
                Optional.ofNullable(plus).map(AmountView::toAmount),
                Optional.ofNullable(ability),
                as);
    }
}
