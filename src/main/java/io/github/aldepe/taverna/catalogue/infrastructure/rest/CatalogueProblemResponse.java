package io.github.aldepe.taverna.catalogue.infrastructure.rest;

import io.github.aldepe.taverna.catalogue.domain.CatalogueProblem;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema.RequiredMode;

/** Only describes the errors in the contract. The platform writes them. */
record CatalogueProblemResponse(
        @Schema(requiredMode = RequiredMode.REQUIRED) int status,
        String detail,

        @Schema(enumAsRef = true, description = "Only when a rule refused it")
        CatalogueProblem reason) {}
