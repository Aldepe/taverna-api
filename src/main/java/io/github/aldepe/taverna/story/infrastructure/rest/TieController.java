package io.github.aldepe.taverna.story.infrastructure.rest;

import io.github.aldepe.taverna.identity.SignedInAccount;
import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.story.application.ReadTies;
import io.github.aldepe.taverna.story.application.WriteTies;
import io.github.aldepe.taverna.story.application.WriteTies.Writing;
import io.github.aldepe.taverna.story.domain.Mention;
import io.github.aldepe.taverna.story.domain.TieId;
import io.github.aldepe.taverna.story.domain.TieKind;
import io.github.aldepe.taverna.story.infrastructure.view.ReadersView;
import io.github.aldepe.taverna.story.infrastructure.view.TieView;
import io.github.aldepe.taverna.story.infrastructure.view.TieView.TieEndView;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema.RequiredMode;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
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
@RequestMapping(path = "/api/v1/campaigns/{campaign}/ties", produces = MediaType.APPLICATION_JSON_VALUE)
@Tag(name = "ties")
@ApiResponse(
        responseCode = "4XX",
        description = "A rule does not allow it, or there is no such tie for whoever is asking",
        content =
                @Content(
                        mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                        schema = @Schema(implementation = StoryProblemResponse.class)))
class TieController {

    private static final int LINE = 200;

    private final ReadTies readTies;
    private final WriteTies writeTies;

    TieController(ReadTies readTies, WriteTies writeTies) {
        this.readTies = readTies;
        this.writeTies = writeTies;
    }

    @GetMapping
    @Operation(
            operationId = "listTies",
            summary = "What everything has to do with everything, as far as whoever asks knows")
    @ApiResponse(responseCode = "200")
    TiesResponse list(@AuthenticationPrincipal SignedInAccount me, @PathVariable UUID campaign) {
        var answer = readTies.execute(new CampaignId(campaign), me.id());
        return new TiesResponse(
                answer.ties().stream().map(TieView::of).toList(),
                answer.mentions().stream().map(MentionResponse::of).toList());
    }

    @PostMapping
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(
            operationId = "addTie",
            summary = "Write what two things have to do with each other. A player, only about their character")
    void add(
            @AuthenticationPrincipal SignedInAccount me,
            @PathVariable UUID campaign,
            @Valid @RequestBody AddTieRequest body) {
        writeTies.add(
                new CampaignId(campaign),
                me.id(),
                new TieId(body.id()),
                body.from().toEnd(),
                body.to().toEnd(),
                new Writing(
                        body.kind(),
                        body.words(),
                        body.back(),
                        body.readers().everybody(),
                        body.readers().some()));
    }

    @PutMapping("/{tie}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(operationId = "writeTie", summary = "Change a tie. The DM, or its author")
    void write(
            @AuthenticationPrincipal SignedInAccount me,
            @PathVariable UUID campaign,
            @PathVariable UUID tie,
            @Valid @RequestBody WriteTieRequest body) {
        writeTies.change(
                new CampaignId(campaign),
                me.id(),
                new TieId(tie),
                new Writing(
                        body.kind(),
                        body.words(),
                        body.back(),
                        body.readers().everybody(),
                        body.readers().some()),
                body.version());
    }

    @DeleteMapping("/{tie}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(operationId = "deleteTie", summary = "Delete a tie. The DM, or its author")
    void delete(@AuthenticationPrincipal SignedInAccount me, @PathVariable UUID campaign, @PathVariable UUID tie) {
        writeTies.delete(new CampaignId(campaign), me.id(), new TieId(tie));
    }

    record TiesResponse(
            @Schema(requiredMode = RequiredMode.REQUIRED) List<TieView> ties,

            @Schema(requiredMode = RequiredMode.REQUIRED, description = "Where a page comes out in another one")
            List<MentionResponse> mentions) {}

    record MentionResponse(
            @Schema(requiredMode = RequiredMode.REQUIRED) UUID from,
            @Schema(requiredMode = RequiredMode.REQUIRED) UUID to) {

        static MentionResponse of(Mention mention) {
            return new MentionResponse(mention.from().value(), mention.to().value());
        }
    }

    record AddTieRequest(
            @Schema(requiredMode = RequiredMode.REQUIRED, description = "The web chooses it") @NotNull
            UUID id,

            @Schema(requiredMode = RequiredMode.REQUIRED) @NotNull
            TieEndView from,

            @Schema(requiredMode = RequiredMode.REQUIRED) @NotNull
            TieEndView to,

            @Schema(requiredMode = RequiredMode.REQUIRED, enumAsRef = true) @NotNull
            TieKind kind,

            @NotNull @Size(max = LINE) String words,

            @Schema(description = "Empty when it reads the same from both sides") @NotNull @Size(max = LINE)
            String back,

            @Schema(
                    requiredMode = RequiredMode.REQUIRED,
                    description = "A player can only choose between everybody and nobody but the DM")
            @NotNull
            @Valid
            ReadersView readers) {}

    record WriteTieRequest(
            @Schema(requiredMode = RequiredMode.REQUIRED, enumAsRef = true) @NotNull
            TieKind kind,

            @NotNull @Size(max = LINE) String words,

            @Schema(description = "Empty when it reads the same from both sides") @NotNull @Size(max = LINE)
            String back,

            @Schema(
                    requiredMode = RequiredMode.REQUIRED,
                    description = "A player can only choose between everybody and nobody but the DM")
            @NotNull
            @Valid
            ReadersView readers,

            @Schema(requiredMode = RequiredMode.REQUIRED) @NotNull
            Integer version) {}
}
