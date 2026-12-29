package io.github.aldepe.taverna.campaigns.infrastructure.rest;

import io.github.aldepe.taverna.campaigns.domain.CampaignProblem;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema.RequiredMode;

/** Only describes the errors in the contract. The platform writes them. */
record CampaignProblemResponse(
        @Schema(requiredMode = RequiredMode.REQUIRED) int status,
        String detail,

        @Schema(enumAsRef = true, description = "Only when a rule refused it")
        CampaignProblem reason) {}
