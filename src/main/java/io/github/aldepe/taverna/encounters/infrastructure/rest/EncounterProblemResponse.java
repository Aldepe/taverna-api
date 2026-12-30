package io.github.aldepe.taverna.encounters.infrastructure.rest;

import io.github.aldepe.taverna.encounters.domain.EncounterProblem;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema.RequiredMode;

/** Only describes the errors in the contract. The platform writes them. */
record EncounterProblemResponse(
        @Schema(requiredMode = RequiredMode.REQUIRED) int status,
        String detail,

        @Schema(enumAsRef = true, description = "Only when a rule refused it")
        EncounterProblem reason) {}
