package io.github.aldepe.taverna.archive.infrastructure.rest;

import io.github.aldepe.taverna.archive.application.MoveCampaigns;
import io.github.aldepe.taverna.archive.application.MoveCampaigns.Arrived;
import io.github.aldepe.taverna.archive.application.MoveCampaigns.Ready;
import io.github.aldepe.taverna.archive.domain.SavedCampaign.Contents;
import io.github.aldepe.taverna.identity.SignedInAccount;
import io.github.aldepe.taverna.platform.AttemptLimiter;
import io.github.aldepe.taverna.shared.CampaignId;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema.RequiredMode;
import io.swagger.v3.oas.annotations.parameters.RequestBody;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.CacheControl;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** A whole campaign in a file: first it is made or it arrives, and then somebody takes it away or says yes to it. */
@RestController
@RequestMapping("/api/v1")
@Tag(name = "campaign-files")
@ApiResponse(
        responseCode = "4XX",
        description = "A rule does not allow it",
        content =
                @Content(
                        mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                        schema = @Schema(implementation = ArchiveProblemResponse.class)))
class CampaignFileController {

    private static final int MOVES_OF_ONE_ACCOUNT = 30;

    private final MoveCampaigns moveCampaigns;
    private final AttemptLimiter attempts;

    CampaignFileController(MoveCampaigns moveCampaigns, AttemptLimiter attempts) {
        this.moveCampaigns = moveCampaigns;
        this.attempts = attempts;
    }

    @PostMapping(path = "/campaigns/{campaign}/files", produces = MediaType.APPLICATION_JSON_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(
            operationId = "saveCampaign",
            summary = "Put the whole campaign in a file, which waits an hour. Only its DM")
    @ApiResponse(responseCode = "201")
    ReadyFileResponse save(@AuthenticationPrincipal SignedInAccount me, @PathVariable UUID campaign) {
        count(me);
        return ReadyFileResponse.of(moveCampaigns.save(new CampaignId(campaign), me.id()));
    }

    @GetMapping(path = "/campaign-files/{file}", produces = MediaType.APPLICATION_OCTET_STREAM_VALUE)
    @Operation(operationId = "takeCampaignFile", summary = "The file itself, for whoever asked for it")
    @ApiResponse(responseCode = "200")
    ResponseEntity<Resource> take(@AuthenticationPrincipal SignedInAccount me, @PathVariable UUID file) {
        var ready = moveCampaigns.take(me.id(), file);
        var name = ContentDisposition.attachment()
                .filename(ready.campaign().fileName(), StandardCharsets.UTF_8)
                .build();
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, name.toString())
                .cacheControl(CacheControl.noStore())
                .contentType(MediaType.APPLICATION_OCTET_STREAM)
                .contentLength(ready.bytes())
                .body(new FileSystemResource(ready.path()));
    }

    @PostMapping(
            path = "/campaign-files",
            consumes = MediaType.APPLICATION_OCTET_STREAM_VALUE,
            produces = MediaType.APPLICATION_JSON_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(
            operationId = "sendCampaignFile",
            summary = "Leave a file here and find out what is in it. Nothing is brought until somebody says yes")
    @RequestBody(
            required = true,
            content =
                    @Content(
                            mediaType = MediaType.APPLICATION_OCTET_STREAM_VALUE,
                            schema = @Schema(type = "string", format = "binary")))
    @ApiResponse(responseCode = "201")
    ArrivedFileResponse send(@AuthenticationPrincipal SignedInAccount me, InputStream content) {
        count(me);
        return ArrivedFileResponse.of(moveCampaigns.receive(me.id(), content));
    }

    @PostMapping(path = "/campaign-files/{file}/campaign", produces = MediaType.APPLICATION_JSON_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(
            operationId = "bringCampaign",
            summary = "Bring the campaign of a file as a new one, whose DM is whoever asks")
    @ApiResponse(responseCode = "201")
    BroughtCampaignResponse bring(@AuthenticationPrincipal SignedInAccount me, @PathVariable UUID file) {
        count(me);
        return new BroughtCampaignResponse(moveCampaigns.bring(me.id(), file).value());
    }

    private void count(SignedInAccount me) {
        attempts.count("move-campaign:" + me.id(), MOVES_OF_ONE_ACCOUNT);
    }

    record ReadyFileResponse(
            @Schema(requiredMode = RequiredMode.REQUIRED) UUID id,
            @Schema(requiredMode = RequiredMode.REQUIRED) String name,
            @Schema(requiredMode = RequiredMode.REQUIRED) long bytes,
            @Schema(requiredMode = RequiredMode.REQUIRED) CampaignContentsResponse contents) {

        static ReadyFileResponse of(Ready file) {
            return new ReadyFileResponse(
                    file.id(),
                    file.campaign().fileName(),
                    file.bytes(),
                    CampaignContentsResponse.of(file.campaign().contents()));
        }
    }

    record ArrivedFileResponse(
            @Schema(requiredMode = RequiredMode.REQUIRED) UUID id,

            @Schema(requiredMode = RequiredMode.REQUIRED, description = "The name of the campaign")
            String name,

            @Schema(requiredMode = RequiredMode.REQUIRED) Instant savedAt,

            @Schema(
                    requiredMode = RequiredMode.REQUIRED,
                    description = "Whether this same Taverna saved it. Only then it can say who is in it")
            boolean ours,

            @Schema(requiredMode = RequiredMode.REQUIRED) CampaignContentsResponse contents,
            @Schema(requiredMode = RequiredMode.REQUIRED) List<TravellerResponse> people) {

        static ArrivedFileResponse of(Arrived arrived) {
            var campaign = arrived.preview().campaign();
            var comeBack = arrived.preview().comeBack();
            return new ArrivedFileResponse(
                    arrived.id(),
                    campaign.name(),
                    campaign.savedAt(),
                    campaign.genuine(),
                    CampaignContentsResponse.of(campaign.contents()),
                    campaign.people().stream()
                            .map(it -> new TravellerResponse(it.name(), it.dm(), comeBack.contains(it.account())))
                            .toList());
        }
    }

    /** Somebody who was in the campaign when it was saved. */
    record TravellerResponse(
            @Schema(requiredMode = RequiredMode.REQUIRED) String name,
            @Schema(requiredMode = RequiredMode.REQUIRED) boolean dm,

            @Schema(
                    requiredMode = RequiredMode.REQUIRED,
                    description = "Whether they would be in it again, because they have an account here")
            boolean comesBack) {}

    record CampaignContentsResponse(
            @Schema(requiredMode = RequiredMode.REQUIRED) int pages,
            @Schema(requiredMode = RequiredMode.REQUIRED) int maps,
            @Schema(requiredMode = RequiredMode.REQUIRED) int images,
            @Schema(requiredMode = RequiredMode.REQUIRED) int characters,
            @Schema(requiredMode = RequiredMode.REQUIRED) int ties,
            @Schema(requiredMode = RequiredMode.REQUIRED) int notes) {

        static CampaignContentsResponse of(Contents contents) {
            return new CampaignContentsResponse(
                    contents.pages(),
                    contents.maps(),
                    contents.images(),
                    contents.characters(),
                    contents.ties(),
                    contents.notes());
        }
    }

    record BroughtCampaignResponse(
            @Schema(requiredMode = RequiredMode.REQUIRED) UUID id) {}
}
