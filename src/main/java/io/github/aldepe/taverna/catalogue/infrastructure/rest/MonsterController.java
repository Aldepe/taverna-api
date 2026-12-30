package io.github.aldepe.taverna.catalogue.infrastructure.rest;

import io.github.aldepe.taverna.catalogue.application.WriteMonsters;
import io.github.aldepe.taverna.catalogue.infrastructure.view.MonsterView;
import io.github.aldepe.taverna.identity.SignedInAccount;
import io.github.aldepe.taverna.platform.AttemptLimiter;
import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.shared.EntryId;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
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

/** They belong to the account, and the campaign only says that whoever asks is a DM. */
@RestController
@RequestMapping(path = "/api/v1/campaigns/{campaign}/monsters", produces = MediaType.APPLICATION_JSON_VALUE)
@Tag(name = "monsters")
@ApiResponse(
        responseCode = "4XX",
        description = "A rule does not allow it, or there is no such monster for whoever is asking",
        content =
                @Content(
                        mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                        schema = @Schema(implementation = CatalogueProblemResponse.class)))
class MonsterController {

    static final int FACES_OF_ONE_ACCOUNT = 200;

    private final WriteMonsters writeMonsters;
    private final AttemptLimiter attempts;

    MonsterController(WriteMonsters writeMonsters, AttemptLimiter attempts) {
        this.writeMonsters = writeMonsters;
        this.attempts = attempts;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(
            operationId = "addMonster",
            summary = "Write a monster. It is in all the campaigns that this person directs. Only the DM")
    void add(
            @AuthenticationPrincipal SignedInAccount me,
            @PathVariable UUID campaign,
            @Valid @RequestBody AddMonsterRequest body) {
        writeMonsters.add(
                new CampaignId(campaign),
                me.id(),
                new EntryId(body.id()),
                body.name(),
                Optional.ofNullable(body.basedOn()).map(EntryId::new),
                body.monster().toMonster());
    }

    @PutMapping("/{monster}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(operationId = "editMonster", summary = "Write it again. The ones on the map stay as they are")
    void edit(
            @AuthenticationPrincipal SignedInAccount me,
            @PathVariable UUID campaign,
            @PathVariable UUID monster,
            @Valid @RequestBody EditMonsterRequest body) {
        writeMonsters.edit(
                new CampaignId(campaign),
                me.id(),
                new EntryId(monster),
                body.name(),
                body.monster().toMonster(),
                body.version());
    }

    @DeleteMapping("/{monster}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(operationId = "deleteMonster", summary = "Delete one that whoever asks has written")
    void delete(@AuthenticationPrincipal SignedInAccount me, @PathVariable UUID campaign, @PathVariable UUID monster) {
        writeMonsters.delete(new CampaignId(campaign), me.id(), new EntryId(monster));
    }

    @PostMapping(path = "/{monster}/face", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(operationId = "putMonsterFace", summary = "Give it an image of its own, instead of a drawing")
    @ApiResponse(responseCode = "201")
    FaceResponse putFace(
            @AuthenticationPrincipal SignedInAccount me,
            @PathVariable UUID campaign,
            @PathVariable UUID monster,
            @RequestPart MultipartFile image)
            throws IOException {
        attempts.count("faces of " + me.id(), FACES_OF_ONE_ACCOUNT);
        return new FaceResponse(writeMonsters
                .putFace(new CampaignId(campaign), me.id(), new EntryId(monster), image.getBytes())
                .value());
    }

    @DeleteMapping("/{monster}/face")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(operationId = "takeMonsterFaceAway", summary = "Go back to its drawing")
    void takeFaceAway(
            @AuthenticationPrincipal SignedInAccount me, @PathVariable UUID campaign, @PathVariable UUID monster) {
        writeMonsters.takeFaceAway(new CampaignId(campaign), me.id(), new EntryId(monster));
    }

    record AddMonsterRequest(
            @Schema(requiredMode = RequiredMode.REQUIRED, description = "The web chooses it") @NotNull
            UUID id,

            @Schema(requiredMode = RequiredMode.REQUIRED) @NotNull @Size(max = 200)
            String name,

            @Schema(description = "The one that it comes from")
            UUID basedOn,

            @Schema(requiredMode = RequiredMode.REQUIRED) @NotNull @Valid
            MonsterView monster) {}

    record EditMonsterRequest(
            @Schema(requiredMode = RequiredMode.REQUIRED) @NotNull @Size(max = 200)
            String name,

            @Schema(requiredMode = RequiredMode.REQUIRED) @NotNull @Valid
            MonsterView monster,

            @Schema(requiredMode = RequiredMode.REQUIRED, description = "The one that was on the screen")
            int version) {}

    record FaceResponse(
            @Schema(requiredMode = RequiredMode.REQUIRED) UUID id) {}
}
