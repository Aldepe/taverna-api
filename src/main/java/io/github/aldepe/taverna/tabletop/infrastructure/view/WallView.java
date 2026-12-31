package io.github.aldepe.taverna.tabletop.infrastructure.view;

import io.github.aldepe.taverna.tabletop.application.BuildWalls.NewWall;
import io.github.aldepe.taverna.tabletop.domain.Point;
import io.github.aldepe.taverna.tabletop.domain.Wall;
import io.github.aldepe.taverna.tabletop.domain.WallId;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema.RequiredMode;
import jakarta.validation.constraints.NotNull;
import java.util.UUID;

@Schema(description = "Nobody sees through it. Its two ends are in pixels of the image")
public record WallView(
        @Schema(requiredMode = RequiredMode.REQUIRED, description = "The web chooses it, so repeating it is safe")
        @NotNull
        UUID id,

        @Schema(requiredMode = RequiredMode.REQUIRED) double fromX,
        @Schema(requiredMode = RequiredMode.REQUIRED) double fromY,
        @Schema(requiredMode = RequiredMode.REQUIRED) double toX,
        @Schema(requiredMode = RequiredMode.REQUIRED) double toY,

        @Schema(requiredMode = RequiredMode.REQUIRED, description = "It can be open")
        boolean door,

        @Schema(requiredMode = RequiredMode.REQUIRED) boolean open) {

    public static WallView of(Wall wall) {
        return new WallView(
                wall.id().value(),
                wall.from().x(),
                wall.from().y(),
                wall.to().x(),
                wall.to().y(),
                wall.kind() == Wall.Kind.DOOR,
                wall.open());
    }

    public NewWall toNewWall() {
        return new NewWall(
                new WallId(id),
                new Point(fromX, fromY),
                new Point(toX, toY),
                door ? Wall.Kind.DOOR : Wall.Kind.WALL,
                open);
    }
}
