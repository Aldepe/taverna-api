package io.github.aldepe.taverna.heroes.infrastructure.rest;

import io.github.aldepe.taverna.heroes.application.LeadParty;
import io.github.aldepe.taverna.heroes.application.ReadHeroes;
import io.github.aldepe.taverna.heroes.application.WriteHero;
import io.github.aldepe.taverna.heroes.application.WriteHero.Draft;
import io.github.aldepe.taverna.heroes.infrastructure.view.BelongingView;
import io.github.aldepe.taverna.heroes.infrastructure.view.BuildView;
import io.github.aldepe.taverna.heroes.infrastructure.view.BuildView.PurseView;
import io.github.aldepe.taverna.heroes.infrastructure.view.HeroNumbersView;
import io.github.aldepe.taverna.heroes.infrastructure.view.HeroView;
import io.github.aldepe.taverna.identity.SignedInAccount;
import io.github.aldepe.taverna.platform.AttemptLimiter;
import io.github.aldepe.taverna.platform.EmblemView;
import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.shared.CreatureId;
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
import java.util.List;
import java.util.Optional;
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
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

/** The sheets of a campaign. What changes in them arrives through the live connection. */
@RestController
@RequestMapping(path = "/api/v1/campaigns/{campaign}/heroes", produces = MediaType.APPLICATION_JSON_VALUE)
@Tag(name = "heroes")
@ApiResponse(
        responseCode = "4XX",
        description = "A rule does not allow it, or there is no such character for whoever is asking",
        content =
                @Content(
                        mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                        schema = @Schema(implementation = HeroProblemResponse.class)))
class HeroController {

    /** In a quarter of an hour. Working out a sheet is not free, and each change of a new one asks for it. */
    static final int RECKONINGS_OF_ONE_ACCOUNT = 3000;

    static final int PORTRAITS_OF_ONE_ACCOUNT = 40;

    private final ReadHeroes readHeroes;
    private final WriteHero writeHero;
    private final LeadParty leadParty;
    private final AttemptLimiter attempts;

    HeroController(ReadHeroes readHeroes, WriteHero writeHero, LeadParty leadParty, AttemptLimiter attempts) {
        this.readHeroes = readHeroes;
        this.writeHero = writeHero;
        this.leadParty = leadParty;
        this.attempts = attempts;
    }

    @GetMapping
    @Operation(
            operationId = "listHeroes",
            summary = "All the characters with a sheet. Of the ones of other players, only their class and their level")
    @ApiResponse(responseCode = "200")
    PartyResponse list(@AuthenticationPrincipal SignedInAccount me, @PathVariable UUID campaign) {
        var party = readHeroes.all(new CampaignId(campaign), me.id());
        return new PartyResponse(
                party.level(), party.heroes().stream().map(HeroView::of).toList());
    }

    @GetMapping("/{hero}")
    @Operation(operationId = "getHero", summary = "A character, as whoever asks can see it")
    @ApiResponse(responseCode = "200")
    HeroView read(@AuthenticationPrincipal SignedInAccount me, @PathVariable UUID campaign, @PathVariable UUID hero) {
        return HeroView.of(readHeroes.one(new CampaignId(campaign), me.id(), new CreatureId(hero)));
    }

    @PostMapping("/reckonings")
    @Operation(
            operationId = "reckonHero",
            summary =
                    "What a sheet would be like with these choices. Nothing is saved: it is for whoever is making one")
    @ApiResponse(responseCode = "200")
    HeroNumbersView reckon(
            @AuthenticationPrincipal SignedInAccount me,
            @PathVariable UUID campaign,
            @Valid @RequestBody BuildView build) {
        attempts.count("reckonings of " + me.id(), RECKONINGS_OF_ONE_ACCOUNT);
        return HeroNumbersView.of(readHeroes.tryOut(new CampaignId(campaign), me.id(), build.toBuild()));
    }

    @PutMapping("/{hero}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(
            operationId = "writeHero",
            summary = "Write the sheet of a character, new or not. Each player theirs, and the DM anybody's")
    void write(
            @AuthenticationPrincipal SignedInAccount me,
            @PathVariable UUID campaign,
            @PathVariable UUID hero,
            @Valid @RequestBody WriteHeroRequest body) {
        writeHero.execute(new CampaignId(campaign), me.id(), new CreatureId(hero), body.toDraft());
    }

    @DeleteMapping("/{hero}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(operationId = "deleteHero", summary = "Delete a character for good, with its tokens on every map")
    void delete(@AuthenticationPrincipal SignedInAccount me, @PathVariable UUID campaign, @PathVariable UUID hero) {
        writeHero.delete(new CampaignId(campaign), me.id(), new CreatureId(hero));
    }

    @PostMapping(path = "/{hero}/portrait", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(operationId = "putPortrait", summary = "Give it an image of its own, instead of a drawing")
    @ApiResponse(responseCode = "201")
    PortraitResponse putPortrait(
            @AuthenticationPrincipal SignedInAccount me,
            @PathVariable UUID campaign,
            @PathVariable UUID hero,
            @RequestPart MultipartFile image)
            throws IOException {
        attempts.count("portraits of " + me.id(), PORTRAITS_OF_ONE_ACCOUNT);
        return new PortraitResponse(writeHero
                .putPortrait(new CampaignId(campaign), me.id(), new CreatureId(hero), image.getBytes())
                .value());
    }

    @DeleteMapping("/{hero}/portrait")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(operationId = "takePortraitAway", summary = "Go back to its drawing")
    void takePortraitAway(
            @AuthenticationPrincipal SignedInAccount me, @PathVariable UUID campaign, @PathVariable UUID hero) {
        writeHero.takePortraitAway(new CampaignId(campaign), me.id(), new CreatureId(hero));
    }

    @PutMapping("/level")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(
            operationId = "grantPartyLevel",
            summary = "Let the whole group go up to a level. Each player chooses what it brings. Only the DM")
    void grantToAll(
            @AuthenticationPrincipal SignedInAccount me,
            @PathVariable UUID campaign,
            @Valid @RequestBody LevelRequest body) {
        leadParty.grant(new CampaignId(campaign), me.id(), body.level());
    }

    @PutMapping("/{hero}/level")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(operationId = "grantLevel", summary = "Let only one of them go up to a level. Only the DM")
    void grant(
            @AuthenticationPrincipal SignedInAccount me,
            @PathVariable UUID campaign,
            @PathVariable UUID hero,
            @Valid @RequestBody LevelRequest body) {
        leadParty.grant(new CampaignId(campaign), me.id(), new CreatureId(hero), body.level());
    }

    @PostMapping("/{hero}/gifts")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(
            operationId = "giveToHero",
            summary = "Give them some things or some coins. Whoever plays with them is told. Only the DM")
    void give(
            @AuthenticationPrincipal SignedInAccount me,
            @PathVariable UUID campaign,
            @PathVariable UUID hero,
            @Valid @RequestBody GiftRequest body) {
        leadParty.give(
                new CampaignId(campaign),
                me.id(),
                new CreatureId(hero),
                body.things().stream().map(BelongingView::toBelonging).toList(),
                body.purse().toPurse());
    }

    record PartyResponse(
            @Schema(requiredMode = RequiredMode.REQUIRED, description = "The one that the DM has granted to the group")
            int level,

            @Schema(requiredMode = RequiredMode.REQUIRED) List<HeroView> heroes) {}

    record WriteHeroRequest(
            @Schema(requiredMode = RequiredMode.REQUIRED) @NotNull @Size(max = 200)
            String name,

            @Schema(requiredMode = RequiredMode.REQUIRED, description = "For its medal, when it does not have an image")
            @NotNull
            @Valid
            EmblemView emblem,

            @Schema(description = "Who plays with it. It only matters when it is the DM who writes it")
            UUID owner,

            @Schema(requiredMode = RequiredMode.REQUIRED) @NotNull @Valid
            BuildView build,

            @Schema(requiredMode = RequiredMode.REQUIRED, description = "The one that was on the screen, or 0")
            int version) {

        Draft toDraft() {
            return new Draft(
                    name, emblem.toEmblem(), Optional.ofNullable(owner).map(AccountId::new), build.toBuild(), version);
        }
    }

    record PortraitResponse(
            @Schema(requiredMode = RequiredMode.REQUIRED) UUID id) {}

    record LevelRequest(
            @Schema(requiredMode = RequiredMode.REQUIRED) int level) {}

    record GiftRequest(
            @Schema(requiredMode = RequiredMode.REQUIRED) @NotNull @Size(max = 40)
            List<@NotNull @Valid BelongingView> things,

            @Schema(requiredMode = RequiredMode.REQUIRED) @NotNull @Valid
            PurseView purse) {}
}
