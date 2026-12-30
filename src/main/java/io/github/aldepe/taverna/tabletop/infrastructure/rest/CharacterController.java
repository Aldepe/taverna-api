package io.github.aldepe.taverna.tabletop.infrastructure.rest;

import io.github.aldepe.taverna.identity.SignedInAccount;
import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.shared.CreatureId;
import io.github.aldepe.taverna.tabletop.application.CareForCharacter;
import io.github.aldepe.taverna.tabletop.application.DeleteCharacter;
import io.github.aldepe.taverna.tabletop.application.ListCharacters;
import io.github.aldepe.taverna.tabletop.domain.BlowId;
import io.github.aldepe.taverna.tabletop.domain.BlowKind;
import io.github.aldepe.taverna.tabletop.domain.Condition;
import io.github.aldepe.taverna.tabletop.infrastructure.view.CreatureView;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema.RequiredMode;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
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
    private final CareForCharacter care;

    CharacterController(ListCharacters listCharacters, DeleteCharacter deleteCharacter, CareForCharacter care) {
        this.listCharacters = listCharacters;
        this.deleteCharacter = deleteCharacter;
        this.care = care;
    }

    @GetMapping
    @Operation(
            operationId = "listCharacters",
            summary =
                    "The creatures that somebody plays with, also the ones that are on no map. Each one gets what they"
                            + " can see")
    @ApiResponse(responseCode = "200")
    CharactersResponse list(@AuthenticationPrincipal SignedInAccount me, @PathVariable UUID campaign) {
        var answer = listCharacters.execute(new CampaignId(campaign), me.id());
        return new CharactersResponse(
                answer.stamp(),
                answer.characters().stream().map(CreatureView::of).toList());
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

    @PostMapping("/{character}/blows")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(
            operationId = "strikeCharacter",
            summary = "Take points away from it, or give them back, without a map. The DM, and whoever plays with it")
    void strike(
            @AuthenticationPrincipal SignedInAccount me,
            @PathVariable UUID campaign,
            @PathVariable UUID character,
            @Valid @RequestBody StrikeCharacterRequest body) {
        care.strike(
                new CampaignId(campaign),
                me.id(),
                new CreatureId(character),
                new BlowId(body.id()),
                body.kind(),
                body.amount());
    }

    @DeleteMapping("/{character}/blows/{blow}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(operationId = "undoCharacterBlow", summary = "As if it had not happened")
    void undo(
            @AuthenticationPrincipal SignedInAccount me,
            @PathVariable UUID campaign,
            @PathVariable UUID character,
            @PathVariable UUID blow) {
        care.undo(new CampaignId(campaign), me.id(), new CreatureId(character), new BlowId(blow));
    }

    @PutMapping("/{character}/states/{condition}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(operationId = "putCharacterState", summary = "In place of the one that there was, if it was already so")
    void put(
            @AuthenticationPrincipal SignedInAccount me,
            @PathVariable UUID campaign,
            @PathVariable UUID character,
            @PathVariable Condition condition,
            @Valid @RequestBody CharacterStateRequest body) {
        care.put(new CampaignId(campaign), me.id(), new CreatureId(character), condition, body.level());
    }

    @DeleteMapping("/{character}/states/{condition}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(operationId = "takeCharacterStateAway", summary = "It is not like that any more")
    void takeAway(
            @AuthenticationPrincipal SignedInAccount me,
            @PathVariable UUID campaign,
            @PathVariable UUID character,
            @PathVariable Condition condition) {
        care.takeAway(new CampaignId(campaign), me.id(), new CreatureId(character), condition);
    }

    record CharactersResponse(
            @Schema(
                    requiredMode = RequiredMode.REQUIRED,
                    description = "The one of the last change. What arrives later has a bigger one")
            long stamp,

            @Schema(requiredMode = RequiredMode.REQUIRED) List<CreatureView> characters) {}

    record StrikeCharacterRequest(
            @Schema(requiredMode = RequiredMode.REQUIRED, description = "The web chooses it, so repeating it is safe")
            @NotNull
            UUID id,

            @Schema(requiredMode = RequiredMode.REQUIRED) @NotNull
            BlowKind kind,

            @Schema(requiredMode = RequiredMode.REQUIRED) int amount) {}

    record CharacterStateRequest(
            @Schema(requiredMode = RequiredMode.REQUIRED, description = "Always 1, except in the exhaustion")
            int level) {}
}
