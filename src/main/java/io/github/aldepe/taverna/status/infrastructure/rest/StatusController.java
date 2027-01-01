package io.github.aldepe.taverna.status.infrastructure.rest;

import io.github.aldepe.taverna.identity.SignedInAccount;
import io.github.aldepe.taverna.platform.RunningVersion;
import io.github.aldepe.taverna.status.Trouble;
import io.github.aldepe.taverna.status.application.ReadDetails;
import io.github.aldepe.taverna.status.application.ReadServerHistory;
import io.github.aldepe.taverna.status.application.ReadTroubles;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema.RequiredMode;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping(path = "/api/v1/status", produces = MediaType.APPLICATION_JSON_VALUE)
@Tag(name = "status")
class StatusController {

    private final ReadServerHistory readServerHistory;
    private final ReadDetails readDetails;
    private final ReadTroubles readTroubles;
    private final RunningVersion version;

    StatusController(
            ReadServerHistory readServerHistory,
            ReadDetails readDetails,
            ReadTroubles readTroubles,
            RunningVersion version) {
        this.readServerHistory = readServerHistory;
        this.readDetails = readDetails;
        this.readTroubles = readTroubles;
        this.version = version;
    }

    @GetMapping
    @Operation(operationId = "getStatus", summary = "Which version is running and since when")
    @ApiResponse(responseCode = "200", description = "The server and its database work")
    @ApiResponse(
            responseCode = "503",
            description = "The database is not responding, or the server is still starting",
            content =
                    @Content(
                            mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                            schema = @Schema(implementation = ProblemDetail.class)))
    StatusResponse status() {
        return readServerHistory
                .execute()
                .map(history -> StatusResponse.of(version.name(), history))
                .orElseThrow(() ->
                        new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "The server is still starting."));
    }

    @GetMapping("/details")
    @Operation(
            operationId = "getStatusDetails",
            summary =
                    "How everything is going: how fast, who is here and when it closed. Only whoever has it in their PC")
    @ApiResponse(responseCode = "200")
    StatusDetailsResponse details(@AuthenticationPrincipal SignedInAccount me) {
        return StatusDetailsResponse.of(readDetails.execute(me.id()));
    }

    @GetMapping("/troubles")
    @Operation(
            operationId = "listTroubles",
            summary = "What has to be looked at. Nothing, when all is well. Only whoever has it in their PC")
    @ApiResponse(responseCode = "200")
    List<TroubleResponse> troubles(@AuthenticationPrincipal SignedInAccount me) {
        return readTroubles.execute(me.id()).stream().map(TroubleResponse::new).toList();
    }

    record TroubleResponse(
            @Schema(requiredMode = RequiredMode.REQUIRED) Trouble kind) {}
}
