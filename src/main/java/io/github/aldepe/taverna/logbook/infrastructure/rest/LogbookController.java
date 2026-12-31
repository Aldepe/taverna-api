package io.github.aldepe.taverna.logbook.infrastructure.rest;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonInclude.Include;
import io.github.aldepe.taverna.identity.SignedInAccount;
import io.github.aldepe.taverna.logbook.application.ReadLogbook;
import io.github.aldepe.taverna.logbook.application.ReadLogbook.Answer;
import io.github.aldepe.taverna.logbook.domain.Written;
import io.github.aldepe.taverna.shared.Deletable;
import io.github.aldepe.taverna.shared.Logbook.Happening;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema.RequiredMode;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.OptionalLong;
import org.springframework.http.MediaType;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping(path = "/api/v1/logbook", produces = MediaType.APPLICATION_JSON_VALUE)
@Tag(name = "logbook")
class LogbookController {

    private final ReadLogbook readLogbook;

    LogbookController(ReadLogbook readLogbook) {
        this.readLogbook = readLogbook;
    }

    @GetMapping
    @Operation(
            operationId = "readLogbook",
            summary =
                    "Who has come in and what has been deleted, the newest first. Only whoever has Taverna in their PC")
    @ApiResponse(responseCode = "200")
    LogbookResponse read(@AuthenticationPrincipal SignedInAccount me, @RequestParam Optional<Long> before) {
        return LogbookResponse.of(
                readLogbook.execute(me.id(), before.map(OptionalLong::of).orElseGet(OptionalLong::empty)));
    }

    record LogbookResponse(
            @Schema(requiredMode = RequiredMode.REQUIRED) List<LogLineResponse> lines,

            @Schema(requiredMode = RequiredMode.REQUIRED, description = "Whether there are older ones")
            boolean more) {

        static LogbookResponse of(Answer answer) {
            return new LogbookResponse(
                    answer.lines().stream().map(LogLineResponse::of).toList(), answer.more());
        }
    }

    @JsonInclude(Include.NON_NULL)
    record LogLineResponse(
            @Schema(requiredMode = RequiredMode.REQUIRED) long id,
            @Schema(requiredMode = RequiredMode.REQUIRED) Happening what,

            @Schema(requiredMode = RequiredMode.REQUIRED, description = "Empty when Taverna does not know them")
            String who,

            @Schema(requiredMode = RequiredMode.REQUIRED, description = "Empty when it was not in any")
            String campaign,

            Deletable kind,

            @Schema(
                    description = "What it was called. It is missing when it is of a campaign of another DM,"
                            + " because it could be a secret")
            String about,

            @Schema(requiredMode = RequiredMode.REQUIRED) boolean fromOutside,
            @Schema(requiredMode = RequiredMode.REQUIRED) String browser,
            @Schema(requiredMode = RequiredMode.REQUIRED) Instant at,

            @Schema(requiredMode = RequiredMode.REQUIRED, description = "The last time, when it was several in a row")
            Instant lastAt,

            @Schema(requiredMode = RequiredMode.REQUIRED) int times) {

        static LogLineResponse of(Written line) {
            return new LogLineResponse(
                    line.id(),
                    line.what(),
                    line.who(),
                    line.campaign(),
                    line.kind().orElse(null),
                    line.about().orElse(null),
                    line.fromOutside(),
                    line.browser(),
                    line.at(),
                    line.lastAt(),
                    line.times());
        }
    }
}
