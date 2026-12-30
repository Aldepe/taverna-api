package io.github.aldepe.taverna.tabletop.infrastructure.live;

import com.fasterxml.jackson.annotation.JsonSubTypes;
import com.fasterxml.jackson.annotation.JsonSubTypes.Type;
import com.fasterxml.jackson.annotation.JsonTypeInfo;
import io.github.aldepe.taverna.tabletop.domain.BlowKind;
import io.github.aldepe.taverna.tabletop.domain.Condition;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema.RequiredMode;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.UUID;

/** What somebody wants to do in a combat. Blows and states are here too, although they do not need one. */
@JsonTypeInfo(use = JsonTypeInfo.Id.NAME, property = "type")
@JsonSubTypes({
    @Type(value = CombatCommand.JoinCombatCommand.class, name = "JOIN_COMBAT"),
    @Type(value = CombatCommand.LeaveCombatCommand.class, name = "LEAVE_COMBAT"),
    @Type(value = CombatCommand.PlayBeforeCommand.class, name = "PLAY_BEFORE"),
    @Type(value = CombatCommand.EndCombatCommand.class, name = "END_COMBAT"),
    @Type(value = CombatCommand.WriteInitiativeCommand.class, name = "WRITE_INITIATIVE"),
    @Type(value = CombatCommand.RollInitiativeCommand.class, name = "ROLL_INITIATIVE"),
    @Type(value = CombatCommand.NextTurnCommand.class, name = "NEXT_TURN"),
    @Type(value = CombatCommand.PreviousTurnCommand.class, name = "PREVIOUS_TURN"),
    @Type(value = CombatCommand.StrikeCommand.class, name = "STRIKE"),
    @Type(value = CombatCommand.UndoBlowsCommand.class, name = "UNDO_BLOWS"),
    @Type(value = CombatCommand.PutStateCommand.class, name = "PUT_STATE"),
    @Type(value = CombatCommand.TakeStateAwayCommand.class, name = "TAKE_STATE_AWAY"),
    @Type(value = CombatCommand.UsePowerCommand.class, name = "USE_POWER")
})
sealed interface CombatCommand {

    @Schema(description = "With the first ones, the combat begins. The monsters roll their initiative. Only the DM")
    record JoinCombatCommand(
            @Schema(requiredMode = RequiredMode.REQUIRED) @NotNull @Size(max = 100)
            List<@NotNull UUID> tokens) implements CombatCommand {}

    @Schema(description = "Only the DM")
    record LeaveCombatCommand(
            @Schema(requiredMode = RequiredMode.REQUIRED) @NotNull
            UUID token) implements CombatCommand {}

    @Schema(description = "Among two who tie, who goes first. Only the DM")
    record PlayBeforeCommand(
            @Schema(requiredMode = RequiredMode.REQUIRED) @NotNull
            UUID token,

            @Schema(requiredMode = RequiredMode.REQUIRED) @NotNull
            UUID other)
            implements CombatCommand {}

    @Schema(description = "Only the DM")
    record EndCombatCommand() implements CombatCommand {}

    @Schema(description = "The DM, and each player the one of their character until the first round")
    record WriteInitiativeCommand(
            @Schema(requiredMode = RequiredMode.REQUIRED) @NotNull
            UUID token,

            @Schema(requiredMode = RequiredMode.REQUIRED) int value)
            implements CombatCommand {}

    @Schema(description = "Twenty sides and its bonus. Whoever already has an initiative keeps it")
    record RollInitiativeCommand(
            @Schema(requiredMode = RequiredMode.REQUIRED) @NotNull
            UUID token) implements CombatCommand {}

    @Schema(
            description = "This turn is over. If it is not the turn of now, nothing happens."
                    + " The DM, and each player with the one of their character")
    record NextTurnCommand(
            @Schema(description = "Who has it. Missing when it is nobody's, as before the first one")
            UUID token,

            @Schema(requiredMode = RequiredMode.REQUIRED) int round)
            implements CombatCommand {}

    @Schema(description = "Back to the one before this. Only the DM")
    record PreviousTurnCommand(
            @Schema(description = "Who has it. Missing when it is nobody's")
            UUID token,

            @Schema(requiredMode = RequiredMode.REQUIRED) int round)
            implements CombatCommand {}

    @Schema(
            description =
                    "The same blow or the same cure for all of these. The DM, and each player with their character")
    record StrikeCommand(
            @Schema(requiredMode = RequiredMode.REQUIRED, enumAsRef = true) @NotNull
            BlowKind kind,

            @Schema(requiredMode = RequiredMode.REQUIRED) int amount,

            @Schema(requiredMode = RequiredMode.REQUIRED) @NotEmpty @Size(max = 100)
            List<@NotNull @Valid TargetView> targets)
            implements CombatCommand {}

    record TargetView(
            @Schema(requiredMode = RequiredMode.REQUIRED, description = "The web chooses it, so repeating it is safe")
            @NotNull
            UUID blow,

            @Schema(requiredMode = RequiredMode.REQUIRED) @NotNull
            UUID token,

            @Schema(requiredMode = RequiredMode.REQUIRED, description = "It only gets half, rounded down")
            boolean half) {}

    @Schema(description = "As if these had not happened")
    record UndoBlowsCommand(
            @Schema(requiredMode = RequiredMode.REQUIRED) @NotEmpty @Size(max = 100)
            List<@NotNull UUID> blows) implements CombatCommand {}

    @Schema(description = "In place of the one that there was, if it was already like that")
    record PutStateCommand(
            @Schema(requiredMode = RequiredMode.REQUIRED) @NotNull
            UUID token,

            @Schema(requiredMode = RequiredMode.REQUIRED, enumAsRef = true) @NotNull
            Condition condition,

            @Schema(requiredMode = RequiredMode.REQUIRED, description = "Always 1, except in the exhaustion")
            int level,

            @Schema(description = "It ends by itself after so many turns of this creature. Only in a combat")
            Integer rounds)
            implements CombatCommand {}

    @Schema(description = "A monster has done something that it can only do a few times. Only the DM")
    record UsePowerCommand(
            @Schema(requiredMode = RequiredMode.REQUIRED) @NotNull
            UUID token,

            @Schema(requiredMode = RequiredMode.REQUIRED, description = "Its place in the list, from 0")
            int power,

            @Schema(
                    requiredMode = RequiredMode.REQUIRED,
                    description = "All the times that it has used it, so that repeating it is safe")
            int used)
            implements CombatCommand {}

    record TakeStateAwayCommand(
            @Schema(requiredMode = RequiredMode.REQUIRED) @NotNull
            UUID token,

            @Schema(requiredMode = RequiredMode.REQUIRED, enumAsRef = true) @NotNull
            Condition condition)
            implements CombatCommand {}
}
