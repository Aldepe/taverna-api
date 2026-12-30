package io.github.aldepe.taverna.catalogue.infrastructure.view;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonInclude.Include;
import io.github.aldepe.taverna.rulebook.Ability;
import io.github.aldepe.taverna.rulebook.Amount;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema.RequiredMode;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.Objects;

@JsonInclude(Include.NON_NULL)
@Schema(description = "How much of something, said in only one of these ways")
public record AmountView(
        Double fixed,

        @Schema(description = "The one that the table of the class has for each level") @Size(max = 40)
        String column,

        @Schema(enumAsRef = true, description = "What this ability adds")
        Ability ability,

        @Schema(description = "With an ability, never less than this")
        Integer least,

        @Schema(description = "The proficiency bonus") Boolean proficiency,
        @Schema(description = "This many times the level") Integer perLevel,
        @Size(max = 20) List<@NotNull @Valid StepView> steps) {

    @Schema(description = "From this level, this many")
    public record StepView(
            @Schema(requiredMode = RequiredMode.REQUIRED) int level,
            @Schema(requiredMode = RequiredMode.REQUIRED) double value) {}

    static AmountView of(Amount amount) {
        return switch (amount) {
            case Amount.Fixed(var value) -> new AmountView(value, null, null, null, null, null, null);
            case Amount.OfColumn(var column) -> new AmountView(null, column, null, null, null, null, null);
            case Amount.OfAbility(var ability, var least) ->
                new AmountView(null, null, ability, least, null, null, null);
            case Amount.OfProficiency() -> new AmountView(null, null, null, null, true, null, null);
            case Amount.PerLevel(var times) -> new AmountView(null, null, null, null, null, times, null);
            case Amount.Steps(var steps) ->
                new AmountView(
                        null,
                        null,
                        null,
                        null,
                        null,
                        null,
                        steps.stream()
                                .map(step -> new StepView(step.level(), step.value()))
                                .toList());
        };
    }

    Amount toAmount() {
        if (column != null) {
            return new Amount.OfColumn(column);
        }
        if (ability != null) {
            return new Amount.OfAbility(ability, Objects.requireNonNullElse(least, 0));
        }
        if (Boolean.TRUE.equals(proficiency)) {
            return new Amount.OfProficiency();
        }
        if (perLevel != null) {
            return new Amount.PerLevel(perLevel);
        }
        if (steps != null) {
            return new Amount.Steps(steps.stream()
                    .map(step -> new Amount.Step(step.level(), step.value()))
                    .toList());
        }
        return new Amount.Fixed(Objects.requireNonNullElse(fixed, 0.0));
    }
}
