package io.github.aldepe.taverna.catalogue.infrastructure.view;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonInclude.Include;
import io.github.aldepe.taverna.rulebook.Ability;
import io.github.aldepe.taverna.rulebook.RollRule.Purpose;
import io.github.aldepe.taverna.rulebook.SpellDeed;
import io.github.aldepe.taverna.rulebook.SpellDeed.Attack;
import io.github.aldepe.taverna.rulebook.SpellDeed.SpellRoll;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema.RequiredMode;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

@JsonInclude(Include.NON_NULL)
@Schema(description = "What is rolled for a spell")
public record SpellDeedView(
        @Schema(enumAsRef = true) Attack attack,
        @Schema(description = "The saving throw against it") Ability save,

        @Schema(description = "Whoever resists it gets half of the damage")
        Boolean half,

        @Size(max = 6) List<@NotNull @Valid SpellRollView> rolls,

        @Schema(description = "It has the same dice again from the levels 5, 11 and 17")
        Boolean cantrip) {

    @JsonInclude(Include.NON_NULL)
    public record SpellRollView(
            @Schema(requiredMode = RequiredMode.REQUIRED) @NotNull @Pattern(regexp = SpellRollView.DICE)
            String dice,

            @Schema(description = "With the ability of whoever casts it")
            Boolean ability,

            @Schema(description = "Of damage, in words") @Size(max = 40)
            String type,

            @Schema(requiredMode = RequiredMode.REQUIRED) @NotNull
            Purpose as,

            @Schema(description = "What a better slot adds") @Pattern(regexp = SpellRollView.DICE)
            String higher,

            @Schema(description = "For how many levels") Integer every) {

        private static final String DICE = "\\d{1,3}(d\\d{1,3})?([+]\\d{1,3})?";
    }

    static SpellDeedView of(SpellDeed deed) {
        return new SpellDeedView(
                deed.attack().orElse(null),
                deed.save().orElse(null),
                deed.half() ? true : null,
                deed.rolls().isEmpty()
                        ? null
                        : deed.rolls().stream()
                                .map(roll -> new SpellRollView(
                                        roll.dice(),
                                        roll.ability() ? true : null,
                                        roll.type().isEmpty() ? null : roll.type(),
                                        roll.purpose(),
                                        roll.higher().isEmpty() ? null : roll.higher(),
                                        roll.higher().isEmpty() ? null : roll.every()))
                                .toList(),
                deed.stronger() ? true : null);
    }

    SpellDeed toDeed() {
        return new SpellDeed(
                Optional.ofNullable(attack),
                Optional.ofNullable(save),
                Boolean.TRUE.equals(half),
                Objects.requireNonNullElse(rolls, List.<SpellRollView>of()).stream()
                        .map(roll -> new SpellRoll(
                                roll.dice(),
                                Boolean.TRUE.equals(roll.ability()),
                                Objects.requireNonNullElse(roll.type(), ""),
                                roll.as(),
                                Objects.requireNonNullElse(roll.higher(), ""),
                                Objects.requireNonNullElse(roll.every(), 1)))
                        .toList(),
                Boolean.TRUE.equals(cantrip));
    }
}
