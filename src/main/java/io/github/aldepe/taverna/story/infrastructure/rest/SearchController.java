package io.github.aldepe.taverna.story.infrastructure.rest;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonInclude.Include;
import io.github.aldepe.taverna.identity.SignedInAccount;
import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.story.application.ListSecrets;
import io.github.aldepe.taverna.story.application.SearchStory;
import io.github.aldepe.taverna.story.domain.Found;
import io.github.aldepe.taverna.story.domain.Found.Fragment;
import io.github.aldepe.taverna.story.domain.Found.InNote;
import io.github.aldepe.taverna.story.domain.Found.InPage;
import io.github.aldepe.taverna.story.domain.Piece;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema.RequiredMode;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.UUID;
import org.springframework.http.MediaType;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Finding things that are in many pages. */
@RestController
@RequestMapping(path = "/api/v1/campaigns/{campaign}", produces = MediaType.APPLICATION_JSON_VALUE)
@Tag(name = "search")
@ApiResponse(
        responseCode = "4XX",
        description = "There is no such campaign for whoever is asking",
        content =
                @Content(
                        mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                        schema = @Schema(implementation = StoryProblemResponse.class)))
class SearchController {

    private final SearchStory searchStory;
    private final ListSecrets listSecrets;

    SearchController(SearchStory searchStory, ListSecrets listSecrets) {
        this.searchStory = searchStory;
        this.listSecrets = listSecrets;
    }

    @GetMapping("/search")
    @Operation(
            operationId = "searchStory",
            summary = "Where these words are, among what whoever asks can read. The best results go first")
    @ApiResponse(responseCode = "200")
    List<FoundResponse> search(
            @AuthenticationPrincipal SignedInAccount me,
            @PathVariable UUID campaign,
            @RequestParam @Size(max = 200) String words) {
        return searchStory.execute(new CampaignId(campaign), me.id(), words).stream()
                .map(FoundResponse::of)
                .toList();
    }

    @GetMapping("/secrets")
    @Operation(operationId = "listSecrets", summary = "All the secrets of the story, open or not. Only the DM")
    @ApiResponse(responseCode = "200")
    List<SecretResponse> secrets(@AuthenticationPrincipal SignedInAccount me, @PathVariable UUID campaign) {
        return listSecrets.execute(new CampaignId(campaign), me.id()).stream()
                .map(SecretResponse::of)
                .toList();
    }

    @JsonInclude(Include.NON_NULL)
    @Schema(description = "It is either in a page or in a note")
    record FoundResponse(
            UUID page,
            UUID note,

            @Schema(
                    requiredMode = RequiredMode.REQUIRED,
                    description = "The text around it, in parts. Empty when what was found is the title of a page")
            List<FragmentResponse> words) {

        static FoundResponse of(Found found) {
            var words = found.words().stream().map(FragmentResponse::of).toList();
            return switch (found.place()) {
                case InPage(var page) -> new FoundResponse(page.value(), null, words);
                case InNote(var note) -> new FoundResponse(null, note.value(), words);
            };
        }
    }

    record FragmentResponse(
            @Schema(requiredMode = RequiredMode.REQUIRED) String text,

            @Schema(requiredMode = RequiredMode.REQUIRED, description = "Whether it is one of the words asked for")
            boolean wanted) {

        static FragmentResponse of(Fragment fragment) {
            return new FragmentResponse(fragment.text(), fragment.wanted());
        }
    }

    record SecretResponse(
            @Schema(requiredMode = RequiredMode.REQUIRED) UUID id,
            @Schema(requiredMode = RequiredMode.REQUIRED) UUID page,
            @Schema(requiredMode = RequiredMode.REQUIRED) String title,
            @Schema(requiredMode = RequiredMode.REQUIRED) String text,

            @Schema(requiredMode = RequiredMode.REQUIRED, description = "Whether some player already knows it")
            boolean open) {

        static SecretResponse of(Piece piece) {
            return new SecretResponse(
                    piece.id().value(),
                    piece.page().value(),
                    piece.content().title(),
                    piece.content().text().value(),
                    piece.readers().since().isPresent());
        }
    }
}
