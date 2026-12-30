package io.github.aldepe.taverna.catalogue.infrastructure.rest;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonInclude.Include;
import io.github.aldepe.taverna.catalogue.application.ChooseBooks;
import io.github.aldepe.taverna.catalogue.application.ChooseBooks.OnTheShelf;
import io.github.aldepe.taverna.catalogue.domain.EntryKind;
import io.github.aldepe.taverna.catalogue.domain.SourceState;
import io.github.aldepe.taverna.catalogue.domain.SourceState.SourceStatus;
import io.github.aldepe.taverna.catalogue.domain.SourceState.SourceTrouble;
import io.github.aldepe.taverna.identity.SignedInAccount;
import io.github.aldepe.taverna.shared.CampaignId;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema.RequiredMode;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.net.URI;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping(path = "/api/v1/campaigns/{campaign}/catalogue/books", produces = MediaType.APPLICATION_JSON_VALUE)
@Tag(name = "books")
@ApiResponse(
        responseCode = "4XX",
        description = "A rule does not allow it, or there is nothing like that for whoever is asking",
        content =
                @Content(
                        mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                        schema = @Schema(implementation = CatalogueProblemResponse.class)))
class BookController {

    private final ChooseBooks chooseBooks;

    BookController(ChooseBooks chooseBooks) {
        this.chooseBooks = chooseBooks;
    }

    @GetMapping
    @Operation(
            operationId = "listBooks",
            summary = "The books with an open licence. A player only sees the ones that their DM has chosen")
    @ApiResponse(responseCode = "200")
    List<BookResponse> list(@AuthenticationPrincipal SignedInAccount me, @PathVariable UUID campaign) {
        return chooseBooks.read(new CampaignId(campaign), me.id()).stream()
                .map(BookResponse::of)
                .toList();
    }

    @PutMapping("/{book}")
    @ResponseStatus(HttpStatus.ACCEPTED)
    @Operation(
            operationId = "chooseBook",
            summary = "The DM wants it in all of their campaigns. If it is not here yet, it arrives after the answer")
    void choose(@AuthenticationPrincipal SignedInAccount me, @PathVariable UUID campaign, @PathVariable String book) {
        chooseBooks.add(new CampaignId(campaign), me.id(), book);
    }

    @DeleteMapping("/{book}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(
            operationId = "leaveBook",
            summary = "The DM does not want it any more. What a character already has from it stays")
    void leave(@AuthenticationPrincipal SignedInAccount me, @PathVariable UUID campaign, @PathVariable String book) {
        chooseBooks.remove(new CampaignId(campaign), me.id(), book);
    }

    @JsonInclude(Include.NON_NULL)
    record BookResponse(
            @Schema(requiredMode = RequiredMode.REQUIRED) String id,
            @Schema(requiredMode = RequiredMode.REQUIRED) String title,
            @Schema(requiredMode = RequiredMode.REQUIRED) String publisher,

            @Schema(requiredMode = RequiredMode.REQUIRED, description = "Empty when it does not say it")
            String authors,

            @Schema(requiredMode = RequiredMode.REQUIRED) List<String> licences,

            @Schema(requiredMode = RequiredMode.REQUIRED, description = "Where whoever publishes it talks about it")
            URI address,

            @Schema(requiredMode = RequiredMode.REQUIRED) List<InsideResponse> contents,
            @Schema(requiredMode = RequiredMode.REQUIRED) boolean chosen,

            @Schema(requiredMode = RequiredMode.REQUIRED, description = "How many of its entries have already arrived")
            int here,

            @Schema(enumAsRef = true, description = "Only when somebody has wanted it")
            SourceStatus state,

            @Schema(enumAsRef = true, description = "Why it did not work the last time")
            SourceTrouble trouble) {

        static BookResponse of(OnTheShelf it) {
            var book = it.book();
            return new BookResponse(
                    book.id(),
                    book.title(),
                    book.publisher(),
                    book.authors(),
                    book.licences(),
                    book.address(),
                    book.contents().entrySet().stream()
                            .map(some -> new InsideResponse(some.getKey(), some.getValue()))
                            .sorted((one, other) -> one.kind().compareTo(other.kind()))
                            .toList(),
                    it.isChosen(),
                    it.here(),
                    it.state().map(SourceState::state).orElse(null),
                    it.state().flatMap(SourceState::trouble).orElse(null));
        }
    }

    @Schema(description = "How many entries of a kind it has")
    record InsideResponse(
            @Schema(requiredMode = RequiredMode.REQUIRED, enumAsRef = true)
            EntryKind kind,

            @Schema(requiredMode = RequiredMode.REQUIRED) int count) {}
}
