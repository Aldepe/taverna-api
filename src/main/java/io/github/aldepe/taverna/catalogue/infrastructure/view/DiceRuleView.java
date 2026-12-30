package io.github.aldepe.taverna.catalogue.infrastructure.view;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonInclude.Include;
import io.github.aldepe.taverna.rulebook.Amount;
import io.github.aldepe.taverna.rulebook.DiceRule;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema.RequiredMode;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

@JsonInclude(Include.NON_NULL)
@Schema(description = "Which dice, said in only one of these ways")
public record DiceRuleView(
        @Schema(description = "Such as 2d8") @Size(max = 20) String text,
        @Size(max = 40) String column,
        @Size(max = 20) List<@NotNull @Valid DiceStepView> steps,

        @Schema(description = "How many, when it depends on something. With this, also the sides") @Valid
        AmountView count,

        Integer sides) {

    @Schema(description = "From this level, these ones")
    public record DiceStepView(
            @Schema(requiredMode = RequiredMode.REQUIRED) int level,

            @Schema(requiredMode = RequiredMode.REQUIRED) @NotNull @Size(max = 20)
            String text) {}

    static DiceRuleView of(DiceRule dice) {
        return switch (dice) {
            case DiceRule.Always(var text) -> new DiceRuleView(text, null, null, null, null);
            case DiceRule.OfColumn(var column) -> new DiceRuleView(null, column, null, null, null);
            case DiceRule.Steps(var steps) ->
                new DiceRuleView(
                        null,
                        null,
                        steps.stream()
                                .map(step -> new DiceStepView(step.level(), step.dice()))
                                .toList(),
                        null,
                        null);
            case DiceRule.Several(var count, var sides) ->
                new DiceRuleView(null, null, null, AmountView.of(count), sides);
        };
    }

    DiceRule toDice() {
        if (column != null) {
            return new DiceRule.OfColumn(column);
        }
        if (steps != null) {
            return new DiceRule.Steps(steps.stream()
                    .map(step -> new DiceRule.Step(step.level(), step.text()))
                    .toList());
        }
        if (sides != null) {
            var many = Optional.ofNullable(count).map(AmountView::toAmount).orElse(Amount.ONE);
            return new DiceRule.Several(many, sides);
        }
        return new DiceRule.Always(Objects.requireNonNullElse(text, ""));
    }
}
