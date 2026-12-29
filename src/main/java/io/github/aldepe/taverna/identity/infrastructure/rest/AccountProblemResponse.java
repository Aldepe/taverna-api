package io.github.aldepe.taverna.identity.infrastructure.rest;

import io.github.aldepe.taverna.identity.domain.AccountProblem;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema.RequiredMode;

/** Only describes the errors in the contract. The platform writes them. */
record AccountProblemResponse(
        @Schema(requiredMode = RequiredMode.REQUIRED) int status,
        String detail,

        @Schema(enumAsRef = true, description = "Only when a rule refused it")
        AccountProblem reason) {}
