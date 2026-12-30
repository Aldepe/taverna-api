package io.github.aldepe.taverna.encounters.infrastructure.rest;

import io.github.aldepe.taverna.encounters.application.BringEnemies;
import io.github.aldepe.taverna.encounters.application.BringEnemies.Arrival;
import io.github.aldepe.taverna.encounters.application.PrepareEncounter;
import io.github.aldepe.taverna.encounters.domain.EncounterProblem;
import io.github.aldepe.taverna.encounters.domain.EnemyId;
import io.github.aldepe.taverna.encounters.domain.Party;
import io.github.aldepe.taverna.encounters.domain.Spot;
import io.github.aldepe.taverna.encounters.infrastructure.view.EncounterView;
import io.github.aldepe.taverna.encounters.infrastructure.view.EncounterView.SpotView;
import io.github.aldepe.taverna.identity.SignedInAccount;
import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.shared.EntryId;
import io.github.aldepe.taverna.shared.MapId;
import io.github.aldepe.taverna.shared.PageId;
import io.github.aldepe.taverna.shared.RefusedException;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema.RequiredMode;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;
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

/** Everything here is only for the DM. An encounter has the identifier of its page. */
@RestController
@RequestMapping(path = "/api/v1/campaigns/{campaign}", produces = MediaType.APPLICATION_JSON_VALUE)
@Tag(name = "encounters")
@ApiResponse(
        responseCode = "4XX",
        description = "A rule does not allow it, or there is no such encounter",
        content =
                @Content(
                        mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                        schema = @Schema(implementation = EncounterProblemResponse.class)))
class EncounterController {

    private final PrepareEncounter prepareEncounter;
    private final BringEnemies bringEnemies;

    EncounterController(PrepareEncounter prepareEncounter, BringEnemies bringEnemies) {
        this.prepareEncounter = prepareEncounter;
        this.bringEnemies = bringEnemies;
    }

    @GetMapping("/encounters/{encounter}")
    @Operation(operationId = "getEncounter", summary = "Who is in it, with their numbers and where they wait")
    @ApiResponse(responseCode = "200")
    EncounterView read(
            @AuthenticationPrincipal SignedInAccount me, @PathVariable UUID campaign, @PathVariable UUID encounter) {
        return EncounterView.of(prepareEncounter.read(new CampaignId(campaign), me.id(), new PageId(encounter)));
    }

    @PutMapping("/encounters/{encounter}/party")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(operationId = "setParty", summary = "Who it is for, which says how hard it is")
    void party(
            @AuthenticationPrincipal SignedInAccount me,
            @PathVariable UUID campaign,
            @PathVariable UUID encounter,
            @Valid @RequestBody PartyRequest body) {
        prepareEncounter.forParty(
                new CampaignId(campaign), me.id(), new PageId(encounter), new Party(body.characters(), body.level()));
    }

    @PutMapping("/encounters/{encounter}/lair")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(operationId = "setLair", summary = "Whether it is in the lair of the monsters")
    void lair(
            @AuthenticationPrincipal SignedInAccount me,
            @PathVariable UUID campaign,
            @PathVariable UUID encounter,
            @Valid @RequestBody LairRequest body) {
        prepareEncounter.inLair(new CampaignId(campaign), me.id(), new PageId(encounter), body.inLair());
    }

    @PostMapping("/encounters/{encounter}/enemies")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(
            operationId = "addEnemy",
            summary = "Add a monster, or somebody of the story who already has the numbers of one")
    void add(
            @AuthenticationPrincipal SignedInAccount me,
            @PathVariable UUID campaign,
            @PathVariable UUID encounter,
            @Valid @RequestBody AddEnemyRequest body) {
        var where = new CampaignId(campaign);
        var page = new PageId(encounter);
        var id = new EnemyId(body.id());
        switch (body.kind()) {
            case MONSTER -> prepareEncounter.addMonster(where, me.id(), page, id, new EntryId(body.who()));
            case PERSON -> prepareEncounter.addPerson(where, me.id(), page, id, new PageId(body.who()));
        }
    }

    @PutMapping("/encounters/{encounter}/enemies/{enemy}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(operationId = "changeEnemy", summary = "How many there are, and how they are different from the others")
    void change(
            @AuthenticationPrincipal SignedInAccount me,
            @PathVariable UUID campaign,
            @PathVariable UUID encounter,
            @PathVariable UUID enemy,
            @Valid @RequestBody ChangeEnemyRequest body) {
        prepareEncounter.change(
                new CampaignId(campaign),
                me.id(),
                new PageId(encounter),
                new EnemyId(enemy),
                body.name(),
                body.count(),
                Optional.ofNullable(body.hitPoints()),
                Optional.ofNullable(body.armorClass()));
    }

    @PutMapping("/encounters/{encounter}/enemies/{enemy}/spots")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(
            operationId = "placeEnemy",
            summary =
                    "Where they wait on the map of the encounter. The ones without a spot arrive where the DM is looking")
    void place(
            @AuthenticationPrincipal SignedInAccount me,
            @PathVariable UUID campaign,
            @PathVariable UUID encounter,
            @PathVariable UUID enemy,
            @Valid @RequestBody SpotsRequest body) {
        prepareEncounter.place(
                new CampaignId(campaign),
                me.id(),
                new PageId(encounter),
                new EnemyId(enemy),
                body.spots().stream().map(SpotView::toSpot).toList());
    }

    @DeleteMapping("/encounters/{encounter}/enemies/{enemy}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(operationId = "removeEnemy", summary = "Take it out of the encounter")
    void remove(
            @AuthenticationPrincipal SignedInAccount me,
            @PathVariable UUID campaign,
            @PathVariable UUID encounter,
            @PathVariable UUID enemy) {
        prepareEncounter.remove(new CampaignId(campaign), me.id(), new PageId(encounter), new EnemyId(enemy));
    }

    @PostMapping("/maps/{map}/arrivals")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(
            operationId = "bringEnemies",
            summary =
                    "Put them on a map, each one with their numbers: the enemies of an encounter, monsters straight from"
                            + " the bestiary, or somebody of the story")
    void bring(
            @AuthenticationPrincipal SignedInAccount me,
            @PathVariable UUID campaign,
            @PathVariable UUID map,
            @Valid @RequestBody ArrivalsRequest body) {
        var where = new CampaignId(campaign);
        var on = new MapId(map);
        switch (body.kind()) {
            case ENEMY -> {
                var encounter = Optional.ofNullable(body.encounter())
                        .orElseThrow(() -> new RefusedException(EncounterProblem.ENEMY_NOT_FOUND));
                bringEnemies.fromEncounter(
                        where, me.id(), new PageId(encounter), on, body.arrivals(EnemyId::new), body.hidden());
            }
            case MONSTER -> bringEnemies.fromBestiary(where, me.id(), on, body.arrivals(EntryId::new), body.hidden());
            case PERSON -> bringEnemies.fromStory(where, me.id(), on, body.arrivals(PageId::new), body.hidden());
        }
    }

    record PartyRequest(
            @Schema(requiredMode = RequiredMode.REQUIRED) int characters,
            @Schema(requiredMode = RequiredMode.REQUIRED) int level) {}

    record LairRequest(
            @Schema(requiredMode = RequiredMode.REQUIRED) boolean inLair) {}

    enum FighterKind {
        MONSTER,
        PERSON
    }

    record AddEnemyRequest(
            @Schema(requiredMode = RequiredMode.REQUIRED, description = "The web chooses it") @NotNull
            UUID id,

            @Schema(requiredMode = RequiredMode.REQUIRED, enumAsRef = true) @NotNull
            FighterKind kind,

            @Schema(
                    requiredMode = RequiredMode.REQUIRED,
                    description = "The entry of a monster or the page of a person")
            @NotNull
            UUID who) {}

    record ChangeEnemyRequest(
            @Schema(requiredMode = RequiredMode.REQUIRED) @NotNull @Size(max = 200)
            String name,

            @Schema(requiredMode = RequiredMode.REQUIRED) int count,

            @Schema(description = "Missing when it has the ones of its monster")
            Integer hitPoints,

            @Schema(description = "Missing when it has the one of its monster")
            Integer armorClass) {}

    record SpotsRequest(
            @Schema(requiredMode = RequiredMode.REQUIRED) @NotNull @Size(max = 40)
            List<@NotNull SpotView> spots) {}

    enum ArrivalKind {
        /** One of the ones of the encounter. */
        ENEMY,
        MONSTER,
        PERSON
    }

    record ArrivalsRequest(
            @Schema(requiredMode = RequiredMode.REQUIRED, enumAsRef = true) @NotNull
            ArrivalKind kind,

            @Schema(description = "Only for its enemies") UUID encounter,

            @Schema(requiredMode = RequiredMode.REQUIRED, description = "The players do not see them yet")
            boolean hidden,

            @Schema(requiredMode = RequiredMode.REQUIRED) @NotEmpty @Size(max = 100)
            List<@NotNull @Valid ArrivalView> arrivals) {

        private <T> List<Arrival<T>> arrivals(Function<UUID, T> who) {
            return arrivals.stream()
                    .map(it -> new Arrival<>(it.token(), who.apply(it.who()), new Spot(it.x(), it.y())))
                    .toList();
        }
    }

    record ArrivalView(
            @Schema(requiredMode = RequiredMode.REQUIRED, description = "The web chooses it, so repeating it is safe")
            @NotNull
            UUID token,

            @Schema(
                    requiredMode = RequiredMode.REQUIRED,
                    description = "The enemy of the encounter, the entry of the monster or the page of the person")
            @NotNull
            UUID who,

            @Schema(requiredMode = RequiredMode.REQUIRED) double x,
            @Schema(requiredMode = RequiredMode.REQUIRED) double y) {}
}
