package io.github.aldepe.taverna.atlas.infrastructure.view;

import io.github.aldepe.taverna.atlas.domain.Mark;
import io.github.aldepe.taverna.atlas.domain.Pin;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema.RequiredMode;
import java.util.UUID;

@Schema(description = "A place of the story on a map. What it is called is in its page")
public record PinView(
        @Schema(requiredMode = RequiredMode.REQUIRED) UUID place,
        @Schema(requiredMode = RequiredMode.REQUIRED) double x,
        @Schema(requiredMode = RequiredMode.REQUIRED) double y,

        @Schema(requiredMode = RequiredMode.REQUIRED, enumAsRef = true)
        Mark mark,

        @Schema(requiredMode = RequiredMode.REQUIRED, minimum = "1", maximum = "3")
        int size,

        @Schema(requiredMode = RequiredMode.REQUIRED, minimum = "-90", maximum = "90", description = "In degrees")
        int turn) {

    public static PinView of(Pin pin) {
        return new PinView(pin.place().value(), pin.at().x(), pin.at().y(), pin.mark(), pin.size(), pin.turn());
    }
}
