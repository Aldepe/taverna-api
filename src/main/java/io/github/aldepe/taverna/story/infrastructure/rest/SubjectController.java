package io.github.aldepe.taverna.story.infrastructure.rest;

import io.github.aldepe.taverna.identity.SignedInAccount;
import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.shared.EntryId;
import io.github.aldepe.taverna.shared.PageId;
import io.github.aldepe.taverna.story.application.ChooseSheet;
import io.github.aldepe.taverna.story.application.ShowEntry;
import io.github.aldepe.taverna.story.infrastructure.view.ReadersView;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema.RequiredMode;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import java.util.Optional;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** The pages that are about something of the catalogue. */
@RestController
@RequestMapping(path = "/api/v1/campaigns/{campaign}", produces = MediaType.APPLICATION_JSON_VALUE)
@Tag(name = "pages")
@ApiResponse(
        responseCode = "4XX",
        description = "A rule does not allow it, or there is nothing like that for whoever is asking",
        content =
                @Content(
                        mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                        schema = @Schema(implementation = StoryProblemResponse.class)))
class SubjectController {

    private final ShowEntry showEntry;
    private final ChooseSheet chooseSheet;

    SubjectController(ShowEntry showEntry, ChooseSheet chooseSheet) {
        this.showEntry = showEntry;
        this.chooseSheet = chooseSheet;
    }

    @PostMapping("/shown-entries")
    @Operation(
            operationId = "showEntry",
            summary =
                    "Show the players something of the catalogue, also if they already knew it. It stays in their diary"
                            + " as a page. Of a monster they only get its name and its medal. Only the DM")
    @ApiResponse(responseCode = "200")
    ShownEntryResponse show(
            @AuthenticationPrincipal SignedInAccount me,
            @PathVariable UUID campaign,
            @Valid @RequestBody ShowEntryRequest body) {
        var page = showEntry.execute(
                new CampaignId(campaign),
                me.id(),
                new PageId(body.page()),
                new EntryId(body.entry()),
                body.readers().everybody(),
                body.readers().some());
        return new ShownEntryResponse(page.value());
    }

    @PutMapping("/pages/{page}/sheet")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(
            operationId = "chooseSheet",
            summary =
                    "Give somebody the numbers of a monster, or take them away. The players do not know it. Only the DM")
    void chooseSheet(
            @AuthenticationPrincipal SignedInAccount me,
            @PathVariable UUID campaign,
            @PathVariable UUID page,
            @Valid @RequestBody ChooseSheetRequest body) {
        chooseSheet.execute(
                new CampaignId(campaign),
                me.id(),
                new PageId(page),
                Optional.ofNullable(body.monster()).map(EntryId::new));
    }

    record ShowEntryRequest(
            @Schema(
                    requiredMode = RequiredMode.REQUIRED,
                    description = "The web chooses it. It is the one of its page, if there was not one already")
            @NotNull
            UUID page,

            @Schema(requiredMode = RequiredMode.REQUIRED) @NotNull
            UUID entry,

            @Schema(requiredMode = RequiredMode.REQUIRED) @NotNull @Valid
            ReadersView readers) {}

    record ShownEntryResponse(
            @Schema(requiredMode = RequiredMode.REQUIRED) UUID page) {}

    record ChooseSheetRequest(
            @Schema(description = "Missing when this person does not fight")
            UUID monster) {}
}
