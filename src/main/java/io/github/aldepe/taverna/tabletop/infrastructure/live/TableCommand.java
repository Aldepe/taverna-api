package io.github.aldepe.taverna.tabletop.infrastructure.live;

import com.fasterxml.jackson.annotation.JsonSubTypes;
import com.fasterxml.jackson.annotation.JsonSubTypes.Type;
import com.fasterxml.jackson.annotation.JsonTypeInfo;
import io.github.aldepe.taverna.tabletop.domain.Colour;
import io.github.aldepe.taverna.tabletop.domain.DrawingKind;
import io.github.aldepe.taverna.tabletop.domain.Thickness;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema.RequiredMode;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.UUID;

/** What somebody wants to do on a map while they play. */
@JsonTypeInfo(use = JsonTypeInfo.Id.NAME, property = "type")
@JsonSubTypes({
    @Type(value = TableCommand.PutTokenCommand.class, name = "PUT_TOKEN"),
    @Type(value = TableCommand.EditTokenCommand.class, name = "EDIT_TOKEN"),
    @Type(value = TableCommand.TurnTokenCommand.class, name = "TURN_TOKEN"),
    @Type(value = TableCommand.RemoveTokenCommand.class, name = "REMOVE_TOKEN"),
    @Type(value = TableCommand.TakeTokenCommand.class, name = "TAKE_TOKEN"),
    @Type(value = TableCommand.CarryTokenCommand.class, name = "CARRY_TOKEN"),
    @Type(value = TableCommand.LetGoTokenCommand.class, name = "LET_GO_TOKEN"),
    @Type(value = TableCommand.MoveTokenCommand.class, name = "MOVE_TOKEN"),
    @Type(value = TableCommand.DrawCommand.class, name = "DRAW"),
    @Type(value = TableCommand.EraseCommand.class, name = "ERASE"),
    @Type(value = TableCommand.EraseEverythingCommand.class, name = "ERASE_EVERYTHING"),
    @Type(value = TableCommand.PointCommand.class, name = "POINT")
})
sealed interface TableCommand {

    @Schema(description = "Only the DM")
    record PutTokenCommand(
            @Schema(requiredMode = RequiredMode.REQUIRED, description = "The web chooses it, so repeating it is safe")
            @NotNull
            UUID id,

            @NotNull @Size(max = 200) String name,

            UUID image,
            @Schema(requiredMode = RequiredMode.REQUIRED) double x,
            @Schema(requiredMode = RequiredMode.REQUIRED) double y,
            @Schema(requiredMode = RequiredMode.REQUIRED) double size,
            @Schema(requiredMode = RequiredMode.REQUIRED) int rotation,
            UUID owner,
            @Schema(requiredMode = RequiredMode.REQUIRED) boolean hidden)
            implements TableCommand {}

    @Schema(description = "Only the DM. What does not come is taken away")
    record EditTokenCommand(
            @Schema(requiredMode = RequiredMode.REQUIRED) @NotNull
            UUID token,

            @NotNull @Size(max = 200) String name,

            UUID image,
            @Schema(requiredMode = RequiredMode.REQUIRED) double size,
            UUID owner,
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

    @Schema(description = "Look here. It is not saved")
    record PointCommand(
            @Schema(requiredMode = RequiredMode.REQUIRED) double x,
            @Schema(requiredMode = RequiredMode.REQUIRED) double y)
            implements TableCommand {}
}
