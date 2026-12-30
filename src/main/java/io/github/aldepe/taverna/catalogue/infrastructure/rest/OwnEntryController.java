package io.github.aldepe.taverna.catalogue.infrastructure.rest;

import io.github.aldepe.taverna.catalogue.application.WriteEntries;
import io.github.aldepe.taverna.catalogue.domain.CatalogueProblem;
import io.github.aldepe.taverna.catalogue.domain.Sheet;
import io.github.aldepe.taverna.catalogue.infrastructure.view.WrittenSheetView;
import io.github.aldepe.taverna.identity.SignedInAccount;
import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.shared.EntryId;
import io.github.aldepe.taverna.shared.RefusedException;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema.RequiredMode;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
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
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * What a DM takes out of their own books or makes up: subclasses, species, backgrounds, feats, spells and things. It
 * belongs to the account, and the players of its campaigns can choose it. The monsters go apart, because they do not see
 * them.
 */
@RestController
@RequestMapping(path = "/api/v1/campaigns/{campaign}/entries", produces = MediaType.APPLICATION_JSON_VALUE)
@Tag(name = "own-entries")
@ApiResponse(
        responseCode = "4XX",
        description = "A rule does not allow it, or there is nothing like that for whoever is asking",
        content =
                @Content(
                        mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                        schema = @Schema(implementation = CatalogueProblemResponse.class)))
class OwnEntryController {

    private final WriteEntries writeEntries;

    OwnEntryController(WriteEntries writeEntries) {
        this.writeEntries = writeEntries;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(
            operationId = "addEntry",
            summary =
                    "Write something for the characters. It is in all the campaigns that this person directs. Only the"
                            + " DM")
    void add(
            @AuthenticationPrincipal SignedInAccount me,
            @PathVariable UUID campaign,
            @Valid @RequestBody AddEntryRequest body) {
        writeEntries.add(
                new CampaignId(campaign),
                me.id(),
                new EntryId(body.id()),
                body.name(),
                Optional.empty(),
                sheetOf(body.sheet()));
    }

    @PutMapping("/{entry}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(operationId = "editEntry", summary = "Write it again. The sheets that have it change with it")
    void edit(
            @AuthenticationPrincipal SignedInAccount me,
            @PathVariable UUID campaign,
            @PathVariable UUID entry,
            @Valid @RequestBody EditEntryRequest body) {
        writeEntries.edit(
                new CampaignId(campaign),
                me.id(),
                new EntryId(entry),
                body.name(),
                sheetOf(body.sheet()),
                body.version());
    }

    @DeleteMapping("/{entry}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(operationId = "deleteEntry", summary = "Delete it, if no character is using it")
    void delete(@AuthenticationPrincipal SignedInAccount me, @PathVariable UUID campaign, @PathVariable UUID entry) {
        writeEntries.delete(new CampaignId(campaign), me.id(), new EntryId(entry));
    }

    private static Sheet sheetOf(WrittenSheetView view) {
        return view.toSheet().orElseThrow(() -> new RefusedException(CatalogueProblem.ENTRY_NOT_VALID));
    }

    record AddEntryRequest(
            @Schema(requiredMode = RequiredMode.REQUIRED, description = "The web chooses it") @NotNull
            UUID id,

            @Schema(requiredMode = RequiredMode.REQUIRED) @NotNull @Size(max = 200)
            String name,

            @Schema(requiredMode = RequiredMode.REQUIRED) @NotNull @Valid
            WrittenSheetView sheet) {}

    record EditEntryRequest(
            @Schema(requiredMode = RequiredMode.REQUIRED) @NotNull @Size(max = 200)
            String name,

            @Schema(requiredMode = RequiredMode.REQUIRED) @NotNull @Valid
            WrittenSheetView sheet,

            @Schema(requiredMode = RequiredMode.REQUIRED, description = "The one that was on the screen")
            int version) {}
}
