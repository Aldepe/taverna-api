package io.github.aldepe.taverna.campaigns.infrastructure.rest;

import io.github.aldepe.taverna.campaigns.domain.Invitation;
import io.github.aldepe.taverna.platform.WebAddress;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema.RequiredMode;
import java.time.Instant;

record InvitationResponse(
        @Schema(requiredMode = RequiredMode.REQUIRED) String link,
        @Schema(requiredMode = RequiredMode.REQUIRED) Instant expiresAt,
        @Schema(requiredMode = RequiredMode.REQUIRED) int maxUses,
        @Schema(requiredMode = RequiredMode.REQUIRED) int uses,

        @Schema(requiredMode = RequiredMode.REQUIRED, description = "False when it has expired or has been used up")
        boolean works) {

    static InvitationResponse of(Invitation invitation, WebAddress web, Instant now) {
        return new InvitationResponse(
                web.join(invitation.secret()),
                invitation.expiresAt(),
                invitation.maxUses(),
                invitation.uses(),
                invitation.worksAt(now));
    }
}
