package io.github.aldepe.taverna.status.infrastructure.rest;

import io.github.aldepe.taverna.status.domain.ServerHistory;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema.RequiredMode;
import java.time.Instant;

record StatusResponse(
        @Schema(requiredMode = RequiredMode.REQUIRED, example = "0.1.0")
        String version,

        @Schema(requiredMode = RequiredMode.REQUIRED, description = "Times the server has been started")
        long starts,

        @Schema(requiredMode = RequiredMode.REQUIRED) Instant firstStartedAt,
        @Schema(requiredMode = RequiredMode.REQUIRED) Instant startedAt) {

    static StatusResponse of(String version, ServerHistory history) {
        return new StatusResponse(version, history.starts(), history.firstStart(), history.lastStart());
    }
}
