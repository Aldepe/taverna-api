package io.github.aldepe.taverna.campaigns.infrastructure.rest;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonInclude.Include;
import io.github.aldepe.taverna.campaigns.application.AcceptInvitation;
import io.github.aldepe.taverna.campaigns.application.CancelInvitation;
import io.github.aldepe.taverna.campaigns.application.InvitePlayers;
import io.github.aldepe.taverna.campaigns.application.ReadInvitation;
import io.github.aldepe.taverna.identity.SignedInAccount;
import io.github.aldepe.taverna.platform.AttemptLimiter;
import io.github.aldepe.taverna.platform.Caller;
import io.github.aldepe.taverna.platform.WebAddress;
import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.shared.Secrets;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema.RequiredMode;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Clock;
import java.util.Optional;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping(path = "/api/v1", produces = MediaType.APPLICATION_JSON_VALUE)
@Tag(name = "invitations")
@ApiResponse(
        responseCode = "4XX",
        description = "A rule does not allow it, or the invitation does not work",
        content =
                @Content(
                        mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                        schema = @Schema(implementation = CampaignProblemResponse.class)))
class InvitationController {

    private static final int PREVIEWS_FROM_HERE = 100;

    private final InvitePlayers invitePlayers;
    private final CancelInvitation cancelInvitation;
    private final ReadInvitation readInvitation;
    private final AcceptInvitation acceptInvitation;
    private final AttemptLimiter attempts;
    private final WebAddress web;
    private final Clock clock;

    InvitationController(
            InvitePlayers invitePlayers,
            CancelInvitation cancelInvitation,
            ReadInvitation readInvitation,
            AcceptInvitation acceptInvitation,
            AttemptLimiter attempts,
            WebAddress web,
            Clock clock) {
        this.invitePlayers = invitePlayers;
        this.cancelInvitation = cancelInvitation;
        this.readInvitation = readInvitation;
        this.acceptInvitation = acceptInvitation;
        this.attempts = attempts;
        this.web = web;
        this.clock = clock;
    }

    @PostMapping("/campaigns/{id}/invitation")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(
            operationId = "createInvitation",
            summary = "Create the link to join. If there was another one, it stops working. Only the DM")
    @ApiResponse(responseCode = "201")
    InvitationResponse create(
            @AuthenticationPrincipal SignedInAccount me,
            @PathVariable UUID id,
            @Valid @RequestBody CreateInvitationRequest body) {
        var invitation = invitePlayers.execute(new CampaignId(id), me.id(), body.days(), body.people());
        return InvitationResponse.of(invitation, web, clock.instant());
    }

    @DeleteMapping("/campaigns/{id}/invitation")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(operationId = "cancelInvitation", summary = "The link stops working at once. Only the DM")
    void cancel(@AuthenticationPrincipal SignedInAccount me, @PathVariable UUID id) {
        cancelInvitation.execute(new CampaignId(id), me.id());
    }

    /** Not a GET, because the secret would end up in the address and from there in the logs. */
    @PostMapping("/invitations/preview")
    @Operation(operationId = "previewInvitation", summary = "Which campaign a link is for. It does not need an account")
    @ApiResponse(responseCode = "200")
    OfferResponse preview(
            @AuthenticationPrincipal SignedInAccount me,
            @Valid @RequestBody InvitationRequest body,
            HttpServletRequest request) {
        attempts.count("invitations from " + Caller.of(request).house(), PREVIEWS_FROM_HERE);
        var offer = readInvitation.execute(
                body.invitation(), Optional.ofNullable(me).map(SignedInAccount::id));
        return new OfferResponse(
                offer.campaign(),
                offer.dm(),
                offer.alreadyIn().map(CampaignId::value).orElse(null));
    }

    @PostMapping("/invitations/acceptance")
    @Operation(operationId = "acceptInvitation", summary = "Join the campaign as a player")
    @ApiResponse(responseCode = "200", description = "Also for whoever was in it already")
    JoinedResponse accept(@AuthenticationPrincipal SignedInAccount me, @Valid @RequestBody InvitationRequest body) {
        return new JoinedResponse(
                acceptInvitation.execute(body.invitation(), me.id()).value());
    }

    record CreateInvitationRequest(
            @Schema(requiredMode = RequiredMode.REQUIRED, description = "How long it lasts") @NotNull
            Integer days,

            @Schema(requiredMode = RequiredMode.REQUIRED, description = "How many can use it") @NotNull
            Integer people) {}

    record InvitationRequest(
            @NotBlank @Size(max = Secrets.LENGTH) String invitation) {

        /** A record prints all its fields, and this one must never end up in a log. */
        @Override
        public String toString() {
            return "InvitationRequest";
        }
    }

    @JsonInclude(Include.NON_NULL)
    record OfferResponse(
            @Schema(requiredMode = RequiredMode.REQUIRED, description = "The name of the campaign")
            String campaign,

            @Schema(requiredMode = RequiredMode.REQUIRED, description = "The name of who invites")
            String dm,

            @Schema(description = "The campaign itself, for whoever is in it already")
            UUID alreadyIn) {}

    record JoinedResponse(
            @Schema(requiredMode = RequiredMode.REQUIRED) UUID campaign) {}
}
