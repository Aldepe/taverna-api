package io.github.aldepe.taverna.tabletop.infrastructure.view;

import io.github.aldepe.taverna.tabletop.domain.SeenToken;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema.RequiredMode;
import java.util.UUID;

@Schema(description = "Stands for a creature on a map. There is only one of each creature")
public record TokenView(
        @Schema(requiredMode = RequiredMode.REQUIRED) UUID id,
        @Schema(requiredMode = RequiredMode.REQUIRED) CreatureView creature,

        @Schema(requiredMode = RequiredMode.REQUIRED, description = "Its centre, in pixels of the image of the map")
        double x,

        @Schema(requiredMode = RequiredMode.REQUIRED) double y,

        @Schema(requiredMode = RequiredMode.REQUIRED, description = "In degrees, clockwise")
        int rotation,

        @Schema(requiredMode = RequiredMode.REQUIRED, description = "Only the DM and its owner see it")
        boolean hidden,

        @Schema(requiredMode = RequiredMode.REQUIRED, description = "To send back when it is moved, turned or hidden")
        int version) {

    public static TokenView of(SeenToken token) {
        return new TokenView(
                token.id().value(),
                CreatureView.of(token.creature()),
                token.at().x(),
                token.at().y(),
                token.rotation(),
                token.hidden(),
                token.version());
    }
}
