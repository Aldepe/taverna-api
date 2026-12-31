package io.github.aldepe.taverna.atlas.infrastructure.view;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonInclude.Include;
import io.github.aldepe.taverna.atlas.domain.Explored;
import io.github.aldepe.taverna.atlas.domain.WorldMap;
import io.github.aldepe.taverna.platform.AreaView;
import io.github.aldepe.taverna.shared.PageId;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema.RequiredMode;
import java.util.UUID;

@JsonInclude(Include.NON_NULL)
@Schema(description = "A map to know where things are. What is on it comes next to it")
public record WorldMapView(
        @Schema(requiredMode = RequiredMode.REQUIRED) UUID id,
        @Schema(requiredMode = RequiredMode.REQUIRED) String name,

        @Schema(requiredMode = RequiredMode.REQUIRED, description = "A player only gets it whole when there is no fog")
        UUID image,

        @Schema(requiredMode = RequiredMode.REQUIRED) int width,
        @Schema(requiredMode = RequiredMode.REQUIRED) int height,

        @Schema(description = "The page of the place that this map is of. Missing when it is not one that they know")
        UUID place,

        @Schema(
                description =
                        "How many there are from its left side to its right side. Missing when nobody has said it")
        Double kilometres,

        @Schema(requiredMode = RequiredMode.REQUIRED, description = "The players can see it")
        boolean shown,

        @Schema(description = "Missing when nothing covers it")
        LandsView lands,

        @Schema(requiredMode = RequiredMode.REQUIRED, description = "To send back when it is edited")
        int version) {

    @JsonInclude(Include.NON_NULL)
    @Schema(description = "Which part of a map is known. A player gets the image in pieces, with only that")
    public record LandsView(
            @Schema(requiredMode = RequiredMode.REQUIRED, description = "How many pixels of the image each cell has")
            int cell,

            @Schema(requiredMode = RequiredMode.REQUIRED, description = AreaView.IN_WORDS)
            String known,

            @Schema(
                    description =
                            "How many pixels around them the group gets to know when it travels. Only for the DM, and"
                                    + " missing when it is none")
            Double reach) {

        static LandsView of(Explored explored) {
            var area = explored.area();
            return new LandsView(area.mesh().cell(), area.toText(), explored.reach() == 0 ? null : explored.reach());
        }
    }

    public static WorldMapView of(WorldMap map) {
        return new WorldMapView(
                map.id().value(),
                map.name(),
                map.image().value(),
                map.width(),
                map.height(),
                map.place().map(PageId::value).orElse(null),
                map.kilometres().orElse(null),
                map.shown(),
                map.explored().map(LandsView::of).orElse(null),
                map.version());
    }
}
