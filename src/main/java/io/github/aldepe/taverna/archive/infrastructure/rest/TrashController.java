package io.github.aldepe.taverna.archive.infrastructure.rest;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonInclude.Include;
import io.github.aldepe.taverna.archive.application.OpenTrash;
import io.github.aldepe.taverna.archive.application.OpenTrash.Found;
import io.github.aldepe.taverna.archive.domain.Discarded;
import io.github.aldepe.taverna.identity.SignedInAccount;
import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.shared.Deletable;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema.RequiredMode;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping(path = "/api/v1", produces = MediaType.APPLICATION_JSON_VALUE)
@Tag(name = "trash")
@ApiResponse(
        responseCode = "4XX",
        description = "A rule does not allow it",
        content =
                @Content(
                        mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                        schema = @Schema(implementation = ArchiveProblemResponse.class)))
class TrashController {

    private final OpenTrash openTrash;

    TrashController(OpenTrash openTrash) {
        this.openTrash = openTrash;
    }

    @GetMapping("/campaigns/{campaign}/trash")
    @Operation(
            operationId = "listTrash",
            summary =
                    "What has been deleted in the last 30 days. The DM sees everything, and a player what they deleted")
    @ApiResponse(responseCode = "200")
    List<DiscardedResponse> inACampaign(@AuthenticationPrincipal SignedInAccount me, @PathVariable UUID campaign) {
        return DiscardedResponse.of(openTrash.in(new CampaignId(campaign), me.id()));
    }

    @GetMapping("/trash")
    @Operation(operationId = "listDeletedCampaigns", summary = "The campaigns that whoever asks has deleted")
    @ApiResponse(responseCode = "200")
    List<DiscardedResponse> campaigns(@AuthenticationPrincipal SignedInAccount me) {
        return DiscardedResponse.of(openTrash.campaigns(me.id()));
    }

    @PostMapping("/trash/{thing}/return")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(operationId = "bringBack", summary = "Put it where it was, as it was")
    void bringBack(@AuthenticationPrincipal SignedInAccount me, @PathVariable UUID thing) {
        openTrash.bringBack(me.id(), thing);
    }

    @DeleteMapping("/trash/{thing}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(operationId = "deleteForGood", summary = "Delete it for good, without waiting")
    void empty(@AuthenticationPrincipal SignedInAccount me, @PathVariable UUID thing) {
        openTrash.empty(me.id(), thing);
    }

    @JsonInclude(Include.NON_NULL)
    record DiscardedResponse(
            @Schema(requiredMode = RequiredMode.REQUIRED) UUID id,
            @Schema(requiredMode = RequiredMode.REQUIRED) Deletable kind,
            @Schema(requiredMode = RequiredMode.REQUIRED) String name,

            @Schema(description = "Who deleted it, if they still have an account")
            String by,

            @Schema(requiredMode = RequiredMode.REQUIRED) Instant deletedAt,

            @Schema(requiredMode = RequiredMode.REQUIRED, description = "When it goes away for good")
            Instant until) {

        static List<DiscardedResponse> of(Found found) {
            return found.things().stream().map(it -> of(it, found.names())).toList();
        }

        private static DiscardedResponse of(Discarded what, Map<AccountId, String> names) {
            return new DiscardedResponse(
                    what.id(),
                    what.kind(),
                    what.name(),
                    what.by().map(names::get).orElse(null),
                    what.at(),
                    what.at().plus(Discarded.KEPT));
        }
    }
}
