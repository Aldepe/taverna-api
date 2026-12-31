package io.github.aldepe.taverna.live.infrastructure.stomp;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonInclude.Include;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema.RequiredMode;

@JsonInclude(Include.NON_NULL)
@Schema(description = "What happened with a command. It only goes to the device that sent it")
record AnswerMessage(
        @Schema(requiredMode = RequiredMode.REQUIRED, description = "The one in the header command-id")
        String command,

        @Schema(requiredMode = RequiredMode.REQUIRED) boolean done,

        @Schema(description = "The rule that refused it, as in the errors of the requests")
        String reason,

        @Schema(description = "Only when something has failed. Whoever looks after Taverna finds it with this")
        String code) {}
