package io.github.aldepe.taverna.campaigns.infrastructure.rest;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonInclude.Include;
import io.github.aldepe.taverna.campaigns.application.CampaignDetails;
import io.github.aldepe.taverna.campaigns.domain.Role;
import io.github.aldepe.taverna.shared.AccountId;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema.RequiredMode;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

@JsonInclude(Include.NON_NULL)
record CampaignResponse(
        @Schema(requiredMode = RequiredMode.REQUIRED) UUID id,
        @Schema(requiredMode = RequiredMode.REQUIRED) String name,
        @Schema(requiredMode = RequiredMode.REQUIRED) String description,

        @Schema(requiredMode = RequiredMode.REQUIRED, description = "To send back when it is edited")
        int version,

        @Schema(requiredMode = RequiredMode.REQUIRED, enumAsRef = true, description = "Of whoever is asking")
        Role role,

        @Schema(requiredMode = RequiredMode.REQUIRED) List<MemberResponse> members,

        @Schema(description = "Only the DM gets it, and only if there is one")
        InvitationResponse invitation) {

    record MemberResponse(
            @Schema(requiredMode = RequiredMode.REQUIRED) UUID account,
            @Schema(requiredMode = RequiredMode.REQUIRED) String name,

            @Schema(requiredMode = RequiredMode.REQUIRED, enumAsRef = true)
            Role role,

            @Schema(requiredMode = RequiredMode.REQUIRED) Instant joinedAt,

            @Schema(requiredMode = RequiredMode.REQUIRED, description = "Whether it is whoever is asking")
            boolean me) {}

    static CampaignResponse of(CampaignDetails details, AccountId me, InvitationResponse invitation) {
        var campaign = details.campaign();
        return new CampaignResponse(
                campaign.id().value(),
                campaign.name(),
                campaign.description(),
                campaign.version(),
                details.role(),
                details.members().stream()
                        .map(member -> new MemberResponse(
                                member.account().value(),
                                member.name(),
                                member.role(),
                                member.joinedAt(),
                                member.account().equals(me)))
                        .toList(),
                invitation);
    }
}
