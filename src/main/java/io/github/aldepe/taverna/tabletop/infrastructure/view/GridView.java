package io.github.aldepe.taverna.tabletop.infrastructure.view;

import io.github.aldepe.taverna.tabletop.domain.Grid;
import io.github.aldepe.taverna.tabletop.domain.GridKind;
import io.github.aldepe.taverna.tabletop.domain.Point;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema.RequiredMode;
import jakarta.validation.constraints.NotNull;

@Schema(description = "The squares or hexagons over a map, in pixels of its image")
public record GridView(
        @Schema(requiredMode = RequiredMode.REQUIRED, enumAsRef = true) @NotNull
        GridKind kind,

        @Schema(requiredMode = RequiredMode.REQUIRED, description = "Between two opposite sides")
        double size,

        @Schema(requiredMode = RequiredMode.REQUIRED, description = "A corner of a square, or the centre of a hexagon")
        double x,

        @Schema(requiredMode = RequiredMode.REQUIRED) double y,
        @Schema(requiredMode = RequiredMode.REQUIRED) boolean visible,

        @Schema(requiredMode = RequiredMode.REQUIRED, description = "How many metres each one is in the game")
        double metres) {

    public static GridView of(Grid grid) {
        return new GridView(
                grid.kind(), grid.size(), grid.start().x(), grid.start().y(), grid.visible(), grid.metres());
    }

    public Grid toGrid() {
        return new Grid(kind, size, new Point(x, y), visible, metres);
    }
}
