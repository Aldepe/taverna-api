package io.github.aldepe.taverna.story.infrastructure.rest;

import io.github.aldepe.taverna.identity.SignedInAccount;
import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.story.application.PlaySession;
import io.github.aldepe.taverna.story.application.SetTheStage;
import io.github.aldepe.taverna.story.domain.PageId;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.Optional;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** What is going on now. Reading it is part of reading the story. */
@RestController
@RequestMapping(path = "/api/v1/campaigns/{campaign}/stage", produces = MediaType.APPLICATION_JSON_VALUE)
@Tag(name = "stage")
@ResponseStatus(HttpStatus.NO_CONTENT)
@ApiResponse(
        responseCode = "4XX",
        description = "A rule does not allow it, or there is no such page",
        content =
                @Content(
                        mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                        schema = @Schema(implementation = StoryProblemResponse.class)))
class StageController {

    private final SetTheStage setTheStage;
    private final PlaySession playSession;

    StageController(SetTheStage setTheStage, PlaySession playSession) {
        this.setTheStage = setTheStage;
        this.playSession = playSession;
    }

    @PutMapping("/scene")
    @Operation(
            operationId = "presentScene",
            summary = "Put a scene on the screen of everybody, or go back to the map. Only the DM")
    void present(
            @AuthenticationPrincipal SignedInAccount me,
            @PathVariable UUID campaign,
            @RequestBody PresentSceneRequest body) {
        setTheStage.execute(
                new CampaignId(campaign),
                me.id(),
                Optional.ofNullable(body.scene()).map(PageId::new));
    }

    @PutMapping("/session")
    @Operation(
            operationId = "playSession",
            summary = "Begin to play a session, or end the one that is open. Only the DM")
    void play(
            @AuthenticationPrincipal SignedInAccount me,
            @PathVariable UUID campaign,
            @RequestBody PlaySessionRequest body) {
        if (body.session() == null) {
            playSession.end(new CampaignId(campaign), me.id());
        } else {
            playSession.begin(new CampaignId(campaign), me.id(), new PageId(body.session()));
        }
    }

    record PresentSceneRequest(
            @Schema(description = "Without one, everybody goes back to the map")
            UUID scene) {}

    record PlaySessionRequest(
            @Schema(description = "Without one, the session is over")
            UUID session) {}
}
