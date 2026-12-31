package io.github.aldepe.taverna.copies.infrastructure.rest;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonInclude.Include;
import io.github.aldepe.taverna.copies.application.CopyRounds.Setback;
import io.github.aldepe.taverna.copies.application.ReadCopies;
import io.github.aldepe.taverna.copies.application.ReadCopies.Shelf;
import io.github.aldepe.taverna.copies.domain.Copy;
import io.github.aldepe.taverna.copies.domain.Copy.CopiedCampaign;
import io.github.aldepe.taverna.copies.domain.CopyProblem;
import io.github.aldepe.taverna.copies.domain.CopyReason;
import io.github.aldepe.taverna.copies.infrastructure.CopyClock;
import io.github.aldepe.taverna.identity.SignedInAccount;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema.RequiredMode;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping(path = "/api/v1/copies", produces = MediaType.APPLICATION_JSON_VALUE)
@Tag(name = "copies")
@ApiResponse(
        responseCode = "4XX",
        description = "A rule does not allow it",
        content =
                @Content(
                        mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                        schema = @Schema(implementation = CopyController.CopyProblemResponse.class)))
class CopyController {

    private final ReadCopies readCopies;
    private final CopyClock clock;

    CopyController(ReadCopies readCopies, CopyClock clock) {
        this.readCopies = readCopies;
        this.clock = clock;
    }

    @GetMapping
    @Operation(
            operationId = "listCopies",
            summary = "The copies of everything, the newest first. Only whoever has Taverna in their PC")
    @ApiResponse(responseCode = "200")
    CopiesResponse list(@AuthenticationPrincipal SignedInAccount me) {
        return CopiesResponse.of(readCopies.execute(me.id()));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.ACCEPTED)
    @Operation(
            operationId = "makeCopy",
            summary = "Make one now. It goes on after the answer, and the list says when it is")
    void make(@AuthenticationPrincipal SignedInAccount me) {
        readCopies.checkBeforeMaking(me.id());
        clock.makeOneNow();
    }

    /** Only describes the errors in the contract. The platform writes them. */
    record CopyProblemResponse(
            @Schema(requiredMode = RequiredMode.REQUIRED) int status,
            String detail,

            @Schema(enumAsRef = true, description = "Only when a rule refused it")
            CopyProblem reason) {}

    @JsonInclude(Include.NON_NULL)
    record CopiesResponse(
            @Schema(
                    requiredMode = RequiredMode.REQUIRED,
                    description =
                            "Whether this Taverna can make them. Only the one that is opened with its scripts can")
            boolean possible,

            @Schema(requiredMode = RequiredMode.REQUIRED, description = "Whether one is being made now")
            boolean busy,

            @Schema(description = "The folder where they also have to be, if there is one")
            String otherPlace,

            @Schema(requiredMode = RequiredMode.REQUIRED) List<CopyResponse> copies,

            @Schema(description = "What went wrong the last time, if anything did")
            SetbackResponse setback) {

        static CopiesResponse of(Shelf shelf) {
            return new CopiesResponse(
                    shelf.possible(),
                    shelf.busy(),
                    shelf.otherPlace().orElse(null),
                    shelf.copies().stream().map(CopyResponse::of).toList(),
                    shelf.setback().map(SetbackResponse::of).orElse(null));
        }
    }

    record CopyResponse(
            @Schema(requiredMode = RequiredMode.REQUIRED) String id,
            @Schema(requiredMode = RequiredMode.REQUIRED) Instant madeAt,
            @Schema(requiredMode = RequiredMode.REQUIRED) CopyReason reason,

            @Schema(
                    requiredMode = RequiredMode.REQUIRED,
                    description = "Whether it has been restored to see that it works")
            boolean tried,

            @Schema(requiredMode = RequiredMode.REQUIRED) long bytes,
            @Schema(requiredMode = RequiredMode.REQUIRED) List<CopiedCampaignResponse> campaigns,
            @Schema(requiredMode = RequiredMode.REQUIRED) boolean here,

            @Schema(requiredMode = RequiredMode.REQUIRED, description = "Whether it is also in the other place")
            boolean away) {

        static CopyResponse of(Copy copy) {
            return new CopyResponse(
                    copy.id(),
                    copy.madeAt(),
                    copy.reason(),
                    copy.tried(),
                    copy.bytes(),
                    copy.campaigns().stream().map(CopiedCampaignResponse::of).toList(),
                    copy.here(),
                    copy.away());
        }
    }

    record CopiedCampaignResponse(
            @Schema(requiredMode = RequiredMode.REQUIRED) UUID id,
            @Schema(requiredMode = RequiredMode.REQUIRED) String name,
            @Schema(requiredMode = RequiredMode.REQUIRED) String dm) {

        static CopiedCampaignResponse of(CopiedCampaign campaign) {
            return new CopiedCampaignResponse(campaign.id().value(), campaign.name(), campaign.dm());
        }
    }

    record SetbackResponse(
            @Schema(requiredMode = RequiredMode.REQUIRED) Setback.Kind kind,

            @Schema(requiredMode = RequiredMode.REQUIRED, description = "What the script said, in English")
            String why,

            @Schema(requiredMode = RequiredMode.REQUIRED) Instant at) {

        static SetbackResponse of(Setback setback) {
            return new SetbackResponse(setback.kind(), setback.why(), setback.at());
        }
    }
}
