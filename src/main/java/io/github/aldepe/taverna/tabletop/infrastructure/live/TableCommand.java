package io.github.aldepe.taverna.tabletop.infrastructure.live;

import com.fasterxml.jackson.annotation.JsonSubTypes;
import com.fasterxml.jackson.annotation.JsonSubTypes.Type;
import com.fasterxml.jackson.annotation.JsonTypeInfo;
import io.github.aldepe.taverna.platform.EmblemView;
import io.github.aldepe.taverna.tabletop.domain.Colour;
import io.github.aldepe.taverna.tabletop.domain.DrawingKind;
import io.github.aldepe.taverna.tabletop.domain.HealthShown;
import io.github.aldepe.taverna.tabletop.domain.Light;
import io.github.aldepe.taverna.tabletop.domain.Thickness;
import io.github.aldepe.taverna.tabletop.infrastructure.view.AreaView;
import io.github.aldepe.taverna.tabletop.infrastructure.view.CreatureView;
import io.github.aldepe.taverna.tabletop.infrastructure.view.WallView;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema.RequiredMode;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.UUID;

/** What somebody wants to do on a map while they play. */
@JsonTypeInfo(use = JsonTypeInfo.Id.NAME, property = "type")
@JsonSubTypes({
    @Type(value = TableCommand.PutTokenCommand.class, name = "PUT_TOKEN"),
    @Type(value = TableCommand.HideTokenCommand.class, name = "HIDE_TOKEN"),
    @Type(value = TableCommand.TurnTokenCommand.class, name = "TURN_TOKEN"),
    @Type(value = TableCommand.RemoveTokenCommand.class, name = "REMOVE_TOKEN"),
    @Type(value = TableCommand.TakeTokenCommand.class, name = "TAKE_TOKEN"),
    @Type(value = TableCommand.CarryTokenCommand.class, name = "CARRY_TOKEN"),
    @Type(value = TableCommand.LetGoTokenCommand.class, name = "LET_GO_TOKEN"),
    @Type(value = TableCommand.MoveTokenCommand.class, name = "MOVE_TOKEN"),
    @Type(value = TableCommand.EditCreatureCommand.class, name = "EDIT_CREATURE"),
    @Type(value = TableCommand.WriteNumbersCommand.class, name = "WRITE_NUMBERS"),
    @Type(value = TableCommand.WriteNotesCommand.class, name = "WRITE_NOTES"),
    @Type(value = TableCommand.ShowHealthCommand.class, name = "SHOW_HEALTH"),
    @Type(value = TableCommand.DrawCommand.class, name = "DRAW"),
    @Type(value = TableCommand.EraseCommand.class, name = "ERASE"),
    @Type(value = TableCommand.EraseEverythingCommand.class, name = "ERASE_EVERYTHING"),
    @Type(value = TableCommand.PointCommand.class, name = "POINT"),
    @Type(value = TableCommand.CarryLightCommand.class, name = "CARRY_LIGHT"),
    @Type(value = TableCommand.UncoverCommand.class, name = "UNCOVER"),
    @Type(value = TableCommand.CoverCommand.class, name = "COVER"),
    @Type(value = TableCommand.BuildCommand.class, name = "BUILD"),
    @Type(value = TableCommand.DemolishCommand.class, name = "DEMOLISH"),
    @Type(value = TableCommand.OpenDoorCommand.class, name = "OPEN_DOOR")
})
sealed interface TableCommand {

    @Schema(description = "Only the DM")
    record PutTokenCommand(
            @Schema(requiredMode = RequiredMode.REQUIRED, description = "The web chooses it, so repeating it is safe")
            @NotNull
            UUID id,

            @Schema(
                    requiredMode = RequiredMode.REQUIRED,
                    description = "If it is already in the campaign, only its identifier counts")
            @NotNull
            @Valid
            CreatureView creature,

            @Schema(requiredMode = RequiredMode.REQUIRED) double x,
            @Schema(requiredMode = RequiredMode.REQUIRED) double y,
            @Schema(requiredMode = RequiredMode.REQUIRED) int rotation,
            @Schema(requiredMode = RequiredMode.REQUIRED) boolean hidden)
            implements TableCommand {}

    @Schema(description = "Hide it from the players, or show it again. Only the DM")
    record HideTokenCommand(
            @Schema(requiredMode = RequiredMode.REQUIRED) @NotNull
            UUID token,

            @Schema(requiredMode = RequiredMode.REQUIRED) boolean hidden,
            @Schema(requiredMode = RequiredMode.REQUIRED) int version)
            implements TableCommand {}

    record TurnTokenCommand(
            @Schema(requiredMode = RequiredMode.REQUIRED) @NotNull
            UUID token,

            @Schema(requiredMode = RequiredMode.REQUIRED) int rotation,
            @Schema(requiredMode = RequiredMode.REQUIRED) int version)
            implements TableCommand {}

    @Schema(description = "Only the DM")
    record RemoveTokenCommand(
            @Schema(requiredMode = RequiredMode.REQUIRED) @NotNull
            UUID token) implements TableCommand {}

    @Schema(description = "From here on nobody else can take it")
    record TakeTokenCommand(
            @Schema(requiredMode = RequiredMode.REQUIRED) @NotNull
            UUID token) implements TableCommand {}

    @Schema(description = "Where it is by now, for the others to see it go by. It is not saved and it has no answer")
    record CarryTokenCommand(
            @Schema(requiredMode = RequiredMode.REQUIRED) @NotNull
            UUID token,

            @Schema(requiredMode = RequiredMode.REQUIRED) double x,
            @Schema(requiredMode = RequiredMode.REQUIRED) double y)
            implements TableCommand {}

    @Schema(description = "It goes back to where it was")
    record LetGoTokenCommand(
            @Schema(requiredMode = RequiredMode.REQUIRED) @NotNull
            UUID token) implements TableCommand {}

    @Schema(description = "Put it down there")
    record MoveTokenCommand(
            @Schema(requiredMode = RequiredMode.REQUIRED) @NotNull
            UUID token,

            @Schema(requiredMode = RequiredMode.REQUIRED) double x,
            @Schema(requiredMode = RequiredMode.REQUIRED) double y,

            @Schema(requiredMode = RequiredMode.REQUIRED, description = "It only matters if it was not in the hand")
            int version)
            implements TableCommand {}

    @Schema(description = "How the creature of a token looks. What does not come is taken away. Only the DM")
    record EditCreatureCommand(
            @Schema(requiredMode = RequiredMode.REQUIRED) @NotNull
            UUID token,

            @NotNull @Size(max = 200) String name,

            UUID image,

            @Schema(description = "What is on its medal when there is no image") @Valid
            EmblemView emblem,

            @Schema(requiredMode = RequiredMode.REQUIRED) double size,
            UUID owner,

            @Schema(requiredMode = RequiredMode.REQUIRED, description = "The one of its sheet")
            int version)
            implements TableCommand {}

    @Schema(description = "What does not come is taken away. The DM, and whoever plays with it")
    record WriteNumbersCommand(
            @Schema(requiredMode = RequiredMode.REQUIRED) @NotNull
            UUID token,

            @Schema(description = "Without it, nobody counts its points")
            Integer maxHealth,

            Integer armorClass,
            @Schema(requiredMode = RequiredMode.REQUIRED) int initiativeBonus,
            @NotNull @Size(max = 200) String speed,

            @Schema(description = "How many metres it sees without any light. Without it, none")
            Double darkvision,

            @Schema(requiredMode = RequiredMode.REQUIRED, description = "The one of its sheet")
            int version)
            implements TableCommand {}

    @Schema(description = "Only the DM")
    record WriteNotesCommand(
            @Schema(requiredMode = RequiredMode.REQUIRED) @NotNull
            UUID token,

            @NotNull @Size(max = 8000) String notes) implements TableCommand {}

    @Schema(description = "How much the players see of its health. Only the DM")
    record ShowHealthCommand(
            @Schema(requiredMode = RequiredMode.REQUIRED) @NotNull
            UUID token,

            @Schema(enumAsRef = true, description = "Without it, as the table says")
            HealthShown shown)
            implements TableCommand {}

    @Schema(description = "The DM, and the players while the DM lets them")
    record DrawCommand(
            @Schema(requiredMode = RequiredMode.REQUIRED, description = "The web chooses it, so repeating it is safe")
            @NotNull
            UUID id,

            @Schema(requiredMode = RequiredMode.REQUIRED, enumAsRef = true) @NotNull
            DrawingKind kind,

            @Schema(description = "An x, its y, the next x...") @NotEmpty @Size(max = 2000)
            List<@NotNull Double> points,

            @Schema(description = "Only for a text") @Size(max = 500)
            String words,

            @Schema(requiredMode = RequiredMode.REQUIRED, enumAsRef = true) @NotNull
            Colour colour,

            @Schema(requiredMode = RequiredMode.REQUIRED, enumAsRef = true) @NotNull
            Thickness thickness,

            @Schema(requiredMode = RequiredMode.REQUIRED) boolean filled,

            @Schema(requiredMode = RequiredMode.REQUIRED, description = "Only counts when it comes from the DM")
            boolean hidden)
            implements TableCommand {}

    @Schema(description = "Each player erases what is theirs, and the DM anything")
    record EraseCommand(
            @Schema(requiredMode = RequiredMode.REQUIRED) @NotNull
            UUID drawing) implements TableCommand {}

    @Schema(description = "All that this person can erase")
    record EraseEverythingCommand() implements TableCommand {}

    @Schema(description = "The DM, and whoever plays with it. Without a light, it puts out the one that it had")
    record CarryLightCommand(
            @Schema(requiredMode = RequiredMode.REQUIRED) @NotNull
            UUID token,

            @Schema(enumAsRef = true) Light light) implements TableCommand {}

    @Schema(description = "Open a part of the fog by hand. Only the DM")
    record UncoverCommand(
            @Schema(requiredMode = RequiredMode.REQUIRED, description = AreaView.IN_WORDS)
            @NotBlank
            @Size(max = AreaView.LONGEST)
            String area,

            @Schema(description = "Only for this player. Without it, for everybody")
            UUID only)
            implements TableCommand {}

    @Schema(description = "Cover it again. For everybody, it is also covered for each one. Only the DM")
    record CoverCommand(
            @Schema(requiredMode = RequiredMode.REQUIRED, description = AreaView.IN_WORDS)
            @NotBlank
            @Size(max = AreaView.LONGEST)
            String area,

            @Schema(description = "Only what was open just for this player")
            UUID only)
            implements TableCommand {}

    @Schema(description = "Only the DM")
    record BuildCommand(
            @Schema(requiredMode = RequiredMode.REQUIRED) @NotEmpty @Size(max = 500)
            List<@NotNull @Valid WallView> walls)
            implements TableCommand {}

    @Schema(description = "Only the DM")
    record DemolishCommand(
            @Schema(requiredMode = RequiredMode.REQUIRED) @NotEmpty @Size(max = 2000)
            List<@NotNull UUID> walls) implements TableCommand {}

    @Schema(description = "Open a door, or close it. Only the DM")
    record OpenDoorCommand(
            @Schema(requiredMode = RequiredMode.REQUIRED) @NotNull
            UUID door,

            @Schema(requiredMode = RequiredMode.REQUIRED) boolean open)
            implements TableCommand {}

    @Schema(description = "Look here. It is not saved")
    record PointCommand(
            @Schema(requiredMode = RequiredMode.REQUIRED) double x,
            @Schema(requiredMode = RequiredMode.REQUIRED) double y)
            implements TableCommand {}
}
