package io.github.aldepe.taverna.tabletop.infrastructure.rest;

import io.github.aldepe.taverna.identity.SignedInAccount;
import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.tabletop.application.DeleteCharacter;
import io.github.aldepe.taverna.tabletop.application.ListCharacters;
import io.github.aldepe.taverna.tabletop.domain.CreatureId;
import io.github.aldepe.taverna.tabletop.infrastructure.view.CreatureView;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping(path = "/api/v1/campaigns/{campaign}/characters", produces = MediaType.APPLICATION_JSON_VALUE)
@Tag(name = "characters")
@ApiResponse(
        responseCode = "4XX",
        description = "A rule does not allow it",
        content =
                @Content(
                        mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                        schema = @Schema(implementation = TabletopProblemResponse.class)))
class CharacterController {

    private final ListCharacters listCharacters;
    private final DeleteCharacter deleteCharacter;

    CharacterController(ListCharacters listCharacters, DeleteCharacter deleteCharacter) {
        this.listCharacters = listCharacters;
        this.deleteCharacter = deleteCharacter;
    }

    @GetMapping
    @Operation(
            operationId = "listCharacters",
            summary = "The creatures that somebody plays with, also the ones that are not on any map. Only the DM")
    @ApiResponse(responseCode = "200")
    List<CreatureView> list(@AuthenticationPrincipal SignedInAccount me, @PathVariable UUID campaign) {
        return listCharacters.execute(new CampaignId(campaign), me.id()).stream()
                .map(CreatureView::of)
                .toList();
    }

    @DeleteMapping("/{character}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(
            operationId = "deleteCharacter",
            summary = "Take it out of the campaign for good, with its tokens on every map. Only the DM")
    void delete(
            @AuthenticationPrincipal SignedInAccount me, @PathVariable UUID campaign, @PathVariable UUID character) {
        deleteCharacter.execute(new CampaignId(campaign), me.id(), new CreatureId(character));
    }
}
