package io.github.aldepe.taverna.status.infrastructure.rest;

import io.github.aldepe.taverna.status.application.ReadServerHistory;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.info.BuildProperties;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping(path = "/api/v1/status", produces = MediaType.APPLICATION_JSON_VALUE)
@Tag(name = "status")
class StatusController {

    private final ReadServerHistory readServerHistory;
    private final String version;

    StatusController(ReadServerHistory readServerHistory, ObjectProvider<BuildProperties> build) {
        this.readServerHistory = readServerHistory;
        // An editor that runs the class directly does not write the build information.
        this.version =
                build.stream().map(BuildProperties::getVersion).findFirst().orElse("development");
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
                .map(history -> StatusResponse.of(version, history))
                .orElseThrow(() ->
                        new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "The server is still starting."));
    }
}
