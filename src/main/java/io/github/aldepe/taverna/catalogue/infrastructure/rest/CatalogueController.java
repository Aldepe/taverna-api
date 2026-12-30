package io.github.aldepe.taverna.catalogue.infrastructure.rest;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonInclude.Include;
import io.github.aldepe.taverna.catalogue.application.AskForUpdate;
import io.github.aldepe.taverna.catalogue.application.ReadCatalogue;
import io.github.aldepe.taverna.catalogue.domain.EntryKind;
import io.github.aldepe.taverna.catalogue.domain.EntrySource;
import io.github.aldepe.taverna.catalogue.domain.Origin.EntryLanguage;
import io.github.aldepe.taverna.catalogue.domain.Question;
import io.github.aldepe.taverna.catalogue.domain.Rarity;
import io.github.aldepe.taverna.catalogue.domain.SourceState;
import io.github.aldepe.taverna.catalogue.domain.SourceState.SourceStatus;
import io.github.aldepe.taverna.catalogue.domain.SourceState.SourceTrouble;
import io.github.aldepe.taverna.catalogue.infrastructure.view.EntryRowView;
import io.github.aldepe.taverna.catalogue.infrastructure.view.EntryView;
import io.github.aldepe.taverna.identity.SignedInAccount;
import io.github.aldepe.taverna.rulebook.CharacterClass;
import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.shared.EntryId;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema.RequiredMode;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.regex.MatchResult;
import java.util.regex.Pattern;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping(path = "/api/v1/campaigns/{campaign}/catalogue", produces = MediaType.APPLICATION_JSON_VALUE)
@Tag(name = "catalogue")
@ApiResponse(
        responseCode = "4XX",
        description = "A rule does not allow it, or there is nothing like that for whoever is asking",
        content =
                @Content(
                        mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                        schema = @Schema(implementation = CatalogueProblemResponse.class)))
class CatalogueController {

    private static final int MAX_WORDS = 8;
    private static final Pattern WORD = Pattern.compile("[\\p{L}\\p{N}]{1,40}");

    private final ReadCatalogue readCatalogue;
    private final AskForUpdate askForUpdate;

    CatalogueController(ReadCatalogue readCatalogue, AskForUpdate askForUpdate) {
        this.readCatalogue = readCatalogue;
        this.askForUpdate = askForUpdate;
    }

    @GetMapping
    @Operation(
            operationId = "lookInCatalogue",
            summary = "What there is in the catalogue. The monsters are only for the DM: the players do not find them")
    @ApiResponse(responseCode = "200")
    List<EntryRowView> look(
            @AuthenticationPrincipal SignedInAccount me,
            @PathVariable UUID campaign,
            @RequestParam @Size(min = 1, max = 10) Set<EntryKind> kinds,
            @Parameter(description = "Some of the words of its name, also in English")
                    @RequestParam(defaultValue = "")
                    @Size(max = 200)
                    String text,
            @Parameter(description = "The type of a monster, the school of a spell, the category of a thing...")
                    @RequestParam(defaultValue = "")
                    @Size(max = 20)
                    Set<@Size(max = 40) String> categories,
            @Parameter(description = "The least challenge of a monster, or the lowest level of a spell")
                    @RequestParam(required = false)
                    Double from,
            @RequestParam(required = false) Double to,
            @RequestParam(required = false) Rarity rarity,
            @Parameter(description = "The class that can cast it") @RequestParam(required = false)
                    CharacterClass forClass,
            @Parameter(description = "Only the published ones in this language, and what the DM has written")
                    @RequestParam(required = false)
                    EntryLanguage language,
            @Parameter(description = "Only the published ones of the rules of this year, and what the DM has written")
                    @RequestParam(required = false)
                    @Size(max = 10)
                    String ruleset,
            @Parameter(description = "Only the ones that the DM has written") @RequestParam(defaultValue = "false")
                    boolean own,
            @RequestParam(defaultValue = "" + Question.MOST) int limit) {
        var question = new Question(
                WORD.matcher(text)
                        .results()
                        .map(MatchResult::group)
                        .limit(MAX_WORDS)
                        .toList(),
                kinds,
                categories,
                Optional.ofNullable(from),
                Optional.ofNullable(to),
                Optional.ofNullable(rarity),
                Optional.ofNullable(forClass),
                Optional.ofNullable(language),
                Optional.ofNullable(ruleset),
                own,
                limit);
        return readCatalogue.look(new CampaignId(campaign), me.id(), question).stream()
                .map(EntryRowView::of)
                .toList();
    }

    @GetMapping("/{entry}")
    @Operation(operationId = "getEntry", summary = "Something of the catalogue, with all of its sheet")
    @ApiResponse(responseCode = "200")
    EntryView read(@AuthenticationPrincipal SignedInAccount me, @PathVariable UUID campaign, @PathVariable UUID entry) {
        return EntryView.of(readCatalogue.read(new CampaignId(campaign), me.id(), new EntryId(entry)));
    }

    @GetMapping("/sources")
    @Operation(
            operationId = "listSources",
            summary = "When each source was asked for the last time, and how it went. Only the DM")
    @ApiResponse(responseCode = "200")
    List<SourceResponse> sources(@AuthenticationPrincipal SignedInAccount me, @PathVariable UUID campaign) {
        return askForUpdate.read(new CampaignId(campaign), me.id()).stream()
                .map(SourceResponse::of)
                .toList();
    }

    @PostMapping("/updates")
    @ResponseStatus(HttpStatus.ACCEPTED)
    @Operation(
            operationId = "updateCatalogue",
            summary = "Look for what is new in the public API. It goes on by itself after the answer. Only the DM")
    void update(@AuthenticationPrincipal SignedInAccount me, @PathVariable UUID campaign) {
        askForUpdate.execute(new CampaignId(campaign), me.id());
    }

    @JsonInclude(Include.NON_NULL)
    record SourceResponse(
            @Schema(requiredMode = RequiredMode.REQUIRED, enumAsRef = true)
            EntrySource source,

            @Schema(description = "Which of its books, when it has several")
            String book,

            @Schema(requiredMode = RequiredMode.REQUIRED, enumAsRef = true)
            SourceStatus state,

            @Schema(requiredMode = RequiredMode.REQUIRED) Instant beganAt,

            @Schema(description = "The last time that it worked")
            Instant succeededAt,

            @Schema(requiredMode = RequiredMode.REQUIRED, description = "How many entries arrived that time")
            int added,

            @Schema(enumAsRef = true, description = "Why it did not work the last time")
            SourceTrouble trouble) {

        static SourceResponse of(SourceState state) {
            return new SourceResponse(
                    state.source().source(),
                    state.source().book().isEmpty() ? null : state.source().book(),
                    state.state(),
                    state.beganAt(),
                    state.succeededAt().orElse(null),
                    state.added(),
                    state.trouble().orElse(null));
        }
    }
}
