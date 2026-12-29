package io.github.aldepe.taverna.story.infrastructure.rest;

import io.github.aldepe.taverna.identity.SignedInAccount;
import io.github.aldepe.taverna.platform.AttemptLimiter;
import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.story.application.ShowPiece;
import io.github.aldepe.taverna.story.application.WritePieces;
import io.github.aldepe.taverna.story.application.WritePieces.NewPiece;
import io.github.aldepe.taverna.story.domain.Content;
import io.github.aldepe.taverna.story.domain.MarkedText;
import io.github.aldepe.taverna.story.domain.PageId;
import io.github.aldepe.taverna.story.domain.PieceId;
import io.github.aldepe.taverna.story.domain.PieceKind;
import io.github.aldepe.taverna.story.infrastructure.view.ReadersView;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema.RequiredMode;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.io.IOException;
import java.util.Optional;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

/** What is inside a page. Everything here is only for the DM. */
@RestController
@RequestMapping(path = "/api/v1/campaigns/{campaign}/pages/{page}/pieces", produces = MediaType.APPLICATION_JSON_VALUE)
@Tag(name = "pieces")
@ResponseStatus(HttpStatus.NO_CONTENT)
@ApiResponse(
        responseCode = "4XX",
        description = "A rule does not allow it, or there is no such page or piece",
        content =
                @io.swagger.v3.oas.annotations.media.Content(
                        mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                        schema = @Schema(implementation = StoryProblemResponse.class)))
class PieceController {

    private final WritePieces writePieces;
    private final ShowPiece showPiece;
    private final AttemptLimiter attempts;

    PieceController(WritePieces writePieces, ShowPiece showPiece, AttemptLimiter attempts) {
        this.writePieces = writePieces;
        this.showPiece = showPiece;
        this.attempts = attempts;
    }

    @PostMapping
    @Operation(operationId = "addPiece", summary = "Add something at the end of a page. A picture has its own way")
    void add(
            @AuthenticationPrincipal SignedInAccount me,
            @PathVariable UUID campaign,
            @PathVariable UUID page,
            @Valid @RequestBody AddPieceRequest body) {
        var content = new Content(body.title(), body.cue(), new MarkedText(body.text()));
        var piece = new NewPiece(
                new PieceId(body.id()),
                body.kind(),
                content,
                Optional.ofNullable(body.link()).map(PageId::new));
        writePieces.add(new CampaignId(campaign), me.id(), new PageId(page), piece);
    }

    @PostMapping(path = "/pictures", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @Operation(operationId = "addPicture", summary = "Add a picture at the end of a page")
    void addPicture(
            @AuthenticationPrincipal SignedInAccount me,
            @PathVariable UUID campaign,
            @PathVariable UUID page,
            @Valid @RequestPart PictureRequest piece,
            @RequestPart MultipartFile image,
            @Schema(description = "The same image, small enough for a list") @RequestPart MultipartFile small)
            throws IOException {
        attempts.count("pictures of " + me.id(), PageController.PICTURES_OF_ONE_ACCOUNT);
        writePieces.addPicture(
                new CampaignId(campaign),
                me.id(),
                new PageId(page),
                new PieceId(piece.id()),
                piece.caption(),
                image.getBytes(),
                small.getBytes());
    }

    @PutMapping("/{piece}")
    @Operation(operationId = "writePiece", summary = "Change what is written in it")
    void write(
            @AuthenticationPrincipal SignedInAccount me,
            @PathVariable UUID campaign,
            @PathVariable UUID page,
            @PathVariable UUID piece,
            @Valid @RequestBody WritePieceRequest body) {
        writePieces.write(
                new CampaignId(campaign),
                me.id(),
                new PageId(page),
                new PieceId(piece),
                new Content(body.title(), body.cue(), new MarkedText(body.text())),
                body.version());
    }

    @PutMapping("/{piece}/done")
    @Operation(operationId = "tickPiece", summary = "Whether a goal or a task is done")
    void tick(
            @AuthenticationPrincipal SignedInAccount me,
            @PathVariable UUID campaign,
            @PathVariable UUID page,
            @PathVariable UUID piece,
            @Valid @RequestBody TickRequest body) {
        writePieces.tick(new CampaignId(campaign), me.id(), new PageId(page), new PieceId(piece), body.done());
    }

    @PutMapping("/{piece}/place")
    @Operation(operationId = "movePiece", summary = "Take it to another place of the page")
    void move(
            @AuthenticationPrincipal SignedInAccount me,
            @PathVariable UUID campaign,
            @PathVariable UUID page,
            @PathVariable UUID piece,
            @RequestBody MovePieceRequest body) {
        writePieces.move(
                new CampaignId(campaign),
                me.id(),
                new PageId(page),
                new PieceId(piece),
                Optional.ofNullable(body.after()).map(PieceId::new));
    }

    @PutMapping("/{piece}/readers")
    @Operation(
            operationId = "showPiece",
            summary = "Decide which players see it. They also get to know its page, and the one that it leads to")
    void show(
            @AuthenticationPrincipal SignedInAccount me,
            @PathVariable UUID campaign,
            @PathVariable UUID page,
            @PathVariable UUID piece,
            @Valid @RequestBody ReadersView body) {
        showPiece.execute(
                new CampaignId(campaign), me.id(), new PageId(page), new PieceId(piece), body.everybody(), body.some());
    }

    @DeleteMapping("/{piece}")
    @Operation(operationId = "deletePiece", summary = "Delete it for good")
    void delete(
            @AuthenticationPrincipal SignedInAccount me,
            @PathVariable UUID campaign,
            @PathVariable UUID page,
            @PathVariable UUID piece) {
        writePieces.delete(new CampaignId(campaign), me.id(), new PageId(page), new PieceId(piece));
    }

    private static final int LINE = Content.MAX_LINE_LENGTH * 2;
    private static final int TEXT = MarkedText.MAX_LENGTH * 2;

    record AddPieceRequest(
            @Schema(requiredMode = RequiredMode.REQUIRED, description = "The web chooses it") @NotNull
            UUID id,

            @Schema(requiredMode = RequiredMode.REQUIRED, enumAsRef = true) @NotNull
            PieceKind kind,

            @NotNull @Size(max = LINE) String title,
            @NotNull @Size(max = LINE) String cue,
            @NotNull @Size(max = TEXT) String text,

            @Schema(description = "The page that a link leads to")
            UUID link) {}

    record PictureRequest(
            @Schema(requiredMode = RequiredMode.REQUIRED, description = "The web chooses it") @NotNull
            UUID id,

            @NotNull @Size(max = LINE) String caption) {}

    record WritePieceRequest(
            @NotNull @Size(max = LINE) String title,
            @NotNull @Size(max = LINE) String cue,
            @NotNull @Size(max = TEXT) String text,

            @Schema(requiredMode = RequiredMode.REQUIRED) @NotNull
            Integer version) {}

    record TickRequest(
            @Schema(requiredMode = RequiredMode.REQUIRED) @NotNull
            Boolean done) {}

    record MovePieceRequest(
            @Schema(description = "The one that will be before it. Without it, it goes first")
            UUID after) {}
}
