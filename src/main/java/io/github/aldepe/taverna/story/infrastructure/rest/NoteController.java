package io.github.aldepe.taverna.story.infrastructure.rest;

import io.github.aldepe.taverna.identity.SignedInAccount;
import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.story.application.ListNotes;
import io.github.aldepe.taverna.story.application.WriteNotes;
import io.github.aldepe.taverna.story.application.WriteNotes.Writing;
import io.github.aldepe.taverna.story.domain.MarkedText;
import io.github.aldepe.taverna.story.domain.NoteId;
import io.github.aldepe.taverna.story.domain.PageId;
import io.github.aldepe.taverna.story.infrastructure.view.NoteView;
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
import java.util.Optional;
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
@RequestMapping(path = "/api/v1/campaigns/{campaign}/notes", produces = MediaType.APPLICATION_JSON_VALUE)
@Tag(name = "notes")
@ApiResponse(
        responseCode = "4XX",
        description = "A rule does not allow it, or there is no such note for whoever is asking",
        content =
                @Content(
                        mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                        schema = @Schema(implementation = StoryProblemResponse.class)))
class NoteController {

    private static final int LINE = 300;
    private static final int TEXT = MarkedText.MAX_LENGTH * 2;

    private final ListNotes listNotes;
    private final WriteNotes writeNotes;

    NoteController(ListNotes listNotes, WriteNotes writeNotes) {
        this.listNotes = listNotes;
        this.writeNotes = writeNotes;
    }

    @GetMapping
    @Operation(
            operationId = "listNotes",
            summary = "The notes of whoever asks and the shared ones. The DM gets the ones of everybody")
    @ApiResponse(responseCode = "200")
    List<NoteView> list(@AuthenticationPrincipal SignedInAccount me, @PathVariable UUID campaign) {
        return listNotes.execute(new CampaignId(campaign), me.id()).stream()
                .map(NoteView::of)
                .toList();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(operationId = "addNote", summary = "Write a new note")
    void add(
            @AuthenticationPrincipal SignedInAccount me,
            @PathVariable UUID campaign,
            @Valid @RequestBody AddNoteRequest body) {
        writeNotes.add(
                new CampaignId(campaign),
                me.id(),
                new NoteId(body.id()),
                Optional.ofNullable(body.page()).map(PageId::new),
                new Writing(body.title(), new MarkedText(body.text()), body.shared()));
    }

    @PutMapping("/{note}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(
            operationId = "writeNote",
            summary = "Change a note. Only its author, unless it is shared. Only its author shares it or stops")
    void write(
            @AuthenticationPrincipal SignedInAccount me,
            @PathVariable UUID campaign,
            @PathVariable UUID note,
            @Valid @RequestBody WriteNoteRequest body) {
        writeNotes.change(
                new CampaignId(campaign),
                me.id(),
                new NoteId(note),
                new Writing(body.title(), new MarkedText(body.text()), body.shared()),
                body.version());
    }

    @DeleteMapping("/{note}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(operationId = "deleteNote", summary = "Delete a note. Its author, and the DM if it is shared")
    void delete(@AuthenticationPrincipal SignedInAccount me, @PathVariable UUID campaign, @PathVariable UUID note) {
        writeNotes.delete(new CampaignId(campaign), me.id(), new NoteId(note));
    }

    record AddNoteRequest(
            @Schema(requiredMode = RequiredMode.REQUIRED, description = "The web chooses it") @NotNull
            UUID id,

            @Schema(description = "The page it is about, if it is about one")
            UUID page,

            @NotNull @Size(max = LINE) String title,
            @NotNull @Size(max = TEXT) String text,

            @Schema(requiredMode = RequiredMode.REQUIRED) @NotNull
            Boolean shared) {}

    record WriteNoteRequest(
            @NotNull @Size(max = LINE) String title,
            @NotNull @Size(max = TEXT) String text,

            @Schema(requiredMode = RequiredMode.REQUIRED) @NotNull
            Boolean shared,

            @Schema(requiredMode = RequiredMode.REQUIRED) @NotNull
            Integer version) {}
}
