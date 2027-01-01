package io.github.aldepe.taverna.live.infrastructure.stomp;

import io.github.aldepe.taverna.live.Done;
import io.github.aldepe.taverna.live.WhoIsHere.Comfort;
import io.github.aldepe.taverna.live.application.Presence;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema.RequiredMode;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import java.util.Optional;
import org.springframework.messaging.handler.annotation.Header;
import org.springframework.messaging.handler.annotation.MessageMapping;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.messaging.simp.SimpMessageHeaderAccessor;
import org.springframework.stereotype.Controller;

/** Each device says from time to time how it goes, so that whoever looks after Taverna knows who has it slow. */
@Controller
class ComfortController {

    private final Presence presence;

    ComfortController(Presence presence) {
        this.presence = presence;
    }

    @MessageMapping("/comfort")
    Done comfort(
            @Header(SimpMessageHeaderAccessor.SESSION_ID_HEADER) String device,
            @Valid @Payload ComfortCommand command) {
        presence.feels(device, new Comfort(Optional.ofNullable(command.frames()), command.delay()));
        return Done.DONE;
    }

    @Schema(description = "How it goes in the device that sends it")
    record ComfortCommand(
            @Schema(description = "The pictures of the map in a second. Only at a table") @Min(0) @Max(1000)
            Integer frames,

            @Schema(
                    requiredMode = RequiredMode.REQUIRED,
                    description = "What the last command took to be answered, in milliseconds")
            @Min(0)
            @Max(600_000)
            int delay) {}
}
