package io.github.aldepe.taverna.campaigns.infrastructure.rest;

import io.github.aldepe.taverna.campaigns.application.CampaignSummary;
import io.github.aldepe.taverna.campaigns.application.CreateCampaign;
import io.github.aldepe.taverna.campaigns.application.DeleteCampaign;
import io.github.aldepe.taverna.campaigns.application.EditCampaign;
import io.github.aldepe.taverna.campaigns.application.LeaveCampaign;
import io.github.aldepe.taverna.campaigns.application.ListCampaigns;
import io.github.aldepe.taverna.campaigns.application.ReadCampaign;
import io.github.aldepe.taverna.campaigns.application.RemovePlayer;
import io.github.aldepe.taverna.campaigns.domain.Campaign;
import io.github.aldepe.taverna.campaigns.domain.CampaignId;
import io.github.aldepe.taverna.campaigns.domain.Role;
import io.github.aldepe.taverna.identity.SignedInAccount;
import io.github.aldepe.taverna.platform.WebAddress;
import io.github.aldepe.taverna.shared.AccountId;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema.RequiredMode;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Clock;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping(path = "/api/v1/campaigns", produces = MediaType.APPLICATION_JSON_VALUE)
@Tag(name = "campaigns")
@ApiResponse(
        responseCode = "4XX",
        description = "A rule does not allow it, or there is no such campaign for whoever is asking",
        content =
                @Content(
                        mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                        schema = @Schema(implementation = CampaignProblemResponse.class)))
class CampaignController {

    private final ListCampaigns listCampaigns;
    private final ReadCampaign readCampaign;
    private final CreateCampaign createCampaign;
    private final EditCampaign editCampaign;
    private final DeleteCampaign deleteCampaign;
    private final RemovePlayer removePlayer;
    private final LeaveCampaign leaveCampaign;
    private final WebAddress web;
    private final Clock clock;

    CampaignController(
            ListCampaigns listCampaigns,
            ReadCampaign readCampaign,
            CreateCampaign createCampaign,
            EditCampaign editCampaign,
            DeleteCampaign deleteCampaign,
            RemovePlayer removePlayer,
            LeaveCampaign leaveCampaign,
            WebAddress web,
            Clock clock) {
        this.listCampaigns = listCampaigns;
        this.readCampaign = readCampaign;
        this.createCampaign = createCampaign;
        this.editCampaign = editCampaign;
        this.deleteCampaign = deleteCampaign;
        this.removePlayer = removePlayer;
        this.leaveCampaign = leaveCampaign;
        this.web = web;
        this.clock = clock;
    }

    @GetMapping
    @Operation(operationId = "listCampaigns", summary = "The campaigns of whoever is asking")
    @ApiResponse(responseCode = "200")
    List<CampaignSummaryResponse> list(@AuthenticationPrincipal SignedInAccount me) {
        return listCampaigns.execute(me.id()).stream()
                .map(CampaignSummaryResponse::of)
                .toList();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(operationId = "createCampaign", summary = "Create a campaign and be its DM")
    @ApiResponse(responseCode = "201")
    CampaignCreatedResponse create(
            @AuthenticationPrincipal SignedInAccount me, @Valid @RequestBody CreateCampaignRequest body) {
        return new CampaignCreatedResponse(createCampaign
                .execute(me.id(), body.name(), body.description())
                .id()
                .value());
    }

    @GetMapping("/{id}")
    @Operation(operationId = "getCampaign", summary = "One of those campaigns, with who is in it")
    @ApiResponse(responseCode = "200")
    CampaignResponse read(@AuthenticationPrincipal SignedInAccount me, @PathVariable UUID id) {
        var details = readCampaign.execute(new CampaignId(id), me.id());
        var invitation = details.invitation()
                .map(found -> InvitationResponse.of(found, web, clock.instant()))
                .orElse(null);
        return CampaignResponse.of(details, me.id(), invitation);
    }

    @PutMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(operationId = "editCampaign", summary = "Change the name and the description. Only the DM")
    void edit(
            @AuthenticationPrincipal SignedInAccount me,
            @PathVariable UUID id,
            @Valid @RequestBody EditCampaignRequest body) {
        editCampaign.execute(new CampaignId(id), me.id(), body.name(), body.description(), body.version());
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(operationId = "deleteCampaign", summary = "Delete the campaign for ever. Only the DM")
    void delete(@AuthenticationPrincipal SignedInAccount me, @PathVariable UUID id) {
        deleteCampaign.execute(new CampaignId(id), me.id());
    }

    @DeleteMapping("/{id}/players/{account}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(operationId = "removePlayer", summary = "Take a player out. Only the DM")
    void removePlayer(@AuthenticationPrincipal SignedInAccount me, @PathVariable UUID id, @PathVariable UUID account) {
        removePlayer.execute(new CampaignId(id), me.id(), new AccountId(account));
    }

    @DeleteMapping("/{id}/membership")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(operationId = "leaveCampaign", summary = "Stop being a player. The DM cannot")
    void leave(@AuthenticationPrincipal SignedInAccount me, @PathVariable UUID id) {
        leaveCampaign.execute(new CampaignId(id), me.id());
    }

    record CampaignSummaryResponse(
            @Schema(requiredMode = RequiredMode.REQUIRED) UUID id,
            @Schema(requiredMode = RequiredMode.REQUIRED) String name,
            @Schema(requiredMode = RequiredMode.REQUIRED) String description,

            @Schema(requiredMode = RequiredMode.REQUIRED, enumAsRef = true, description = "Of whoever is asking")
            Role role,

            @Schema(requiredMode = RequiredMode.REQUIRED, description = "The name of the DM")
            String dm,

            @Schema(requiredMode = RequiredMode.REQUIRED, description = "How many, without the DM")
            int players) {

        static CampaignSummaryResponse of(CampaignSummary summary) {
            return new CampaignSummaryResponse(
                    summary.campaign().id().value(),
                    summary.campaign().name(),
                    summary.campaign().description(),
                    summary.role(),
                    summary.dm(),
                    summary.players());
        }
    }

    record CampaignCreatedResponse(
            @Schema(requiredMode = RequiredMode.REQUIRED) UUID id) {}

    record CreateCampaignRequest(
            @NotBlank @Size(max = 200) String name,

            @NotNull @Size(max = Campaign.MAX_DESCRIPTION_LENGTH * 2)
            String description) {}

    record EditCampaignRequest(
            @NotBlank @Size(max = 200) String name,

            @NotNull @Size(max = Campaign.MAX_DESCRIPTION_LENGTH * 2)
            String description,

            @Schema(requiredMode = RequiredMode.REQUIRED) @NotNull
            Integer version) {}
}
