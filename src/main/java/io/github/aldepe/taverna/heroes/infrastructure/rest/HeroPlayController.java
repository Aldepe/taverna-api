package io.github.aldepe.taverna.heroes.infrastructure.rest;

import io.github.aldepe.taverna.heroes.application.CastSpell;
import io.github.aldepe.taverna.heroes.application.CastSpell.Payment;
import io.github.aldepe.taverna.heroes.application.PlayHero;
import io.github.aldepe.taverna.heroes.application.PlayHero.Changes;
import io.github.aldepe.taverna.heroes.application.RollForHero;
import io.github.aldepe.taverna.heroes.application.TurnInto;
import io.github.aldepe.taverna.heroes.infrastructure.view.PlayView.ConcentrationView;
import io.github.aldepe.taverna.heroes.infrastructure.view.PlayView.DeathSavesView;
import io.github.aldepe.taverna.identity.SignedInAccount;
import io.github.aldepe.taverna.platform.AttemptLimiter;
import io.github.aldepe.taverna.platform.EmblemView;
import io.github.aldepe.taverna.rulebook.Beast;
import io.github.aldepe.taverna.rulebook.Edge;
import io.github.aldepe.taverna.rulebook.Rest;
import io.github.aldepe.taverna.rulebook.RollKind;
import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.shared.CreatureId;
import io.github.aldepe.taverna.shared.EntryId;
import io.github.aldepe.taverna.shared.RollId;
import io.github.aldepe.taverna.shared.TokenId;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema.RequiredMode;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.regex.MatchResult;
import java.util.regex.Pattern;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** What a character does while they play. The dice and the changes arrive through the live connection. */
@RestController
@RequestMapping(path = "/api/v1/campaigns/{campaign}/heroes", produces = MediaType.APPLICATION_JSON_VALUE)
@Tag(name = "hero-play")
@ApiResponse(
        responseCode = "4XX",
        description = "A rule does not allow it, or there is no such character for whoever is asking",
        content =
                @Content(
                        mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                        schema = @Schema(implementation = HeroProblemResponse.class)))
class HeroPlayController {

    /** In a quarter of an hour. */
    static final int ROLLS_OF_ONE_ACCOUNT = 1000;

    private static final int MAX_WORDS = 8;
    private static final double ANY_CHALLENGE = 30;
    private static final Pattern WORD = Pattern.compile("[\\p{L}\\p{N}]{1,40}");

    private final PlayHero playHero;
    private final RollForHero rollForHero;
    private final CastSpell castSpell;
    private final TurnInto turnInto;
    private final AttemptLimiter attempts;

    HeroPlayController(
            PlayHero playHero,
            RollForHero rollForHero,
            CastSpell castSpell,
            TurnInto turnInto,
            AttemptLimiter attempts) {
        this.playHero = playHero;
        this.rollForHero = rollForHero;
        this.castSpell = castSpell;
        this.turnInto = turnInto;
        this.attempts = attempts;
    }

    @PatchMapping("/{hero}/play")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(
            operationId = "playHero",
            summary = "Write down what they have spent, or give it back. What is missing stays as it was")
    void play(
            @AuthenticationPrincipal SignedInAccount me,
            @PathVariable UUID campaign,
            @PathVariable UUID hero,
            @Valid @RequestBody PlayHeroRequest body) {
        playHero.change(new CampaignId(campaign), me.id(), new CreatureId(hero), body.toChanges());
    }

    @PostMapping("/{hero}/rests")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(operationId = "restHero", summary = "A short rest or a long one, with whatever comes back with it")
    void rest(
            @AuthenticationPrincipal SignedInAccount me,
            @PathVariable UUID campaign,
            @PathVariable UUID hero,
            @Valid @RequestBody RestRequest body) {
        playHero.rest(new CampaignId(campaign), me.id(), new CreatureId(hero), body.kind());
    }

    @PostMapping("/{hero}/rolls")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(operationId = "rollForHero", summary = "Roll with the numbers of their sheet")
    void roll(
            @AuthenticationPrincipal SignedInAccount me,
            @PathVariable UUID campaign,
            @PathVariable UUID hero,
            @Valid @RequestBody HeroRollRequest body) {
        attempts.count("rolls of " + me.id(), ROLLS_OF_ONE_ACCOUNT);
        rollForHero.execute(new CampaignId(campaign), me.id(), new CreatureId(hero), body.toWish());
    }

    @PostMapping("/{hero}/casts")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(
            operationId = "castSpell",
            summary = "Pay for a spell and roll what it says. If it needs an attack, the damage is another roll")
    void cast(
            @AuthenticationPrincipal SignedInAccount me,
            @PathVariable UUID campaign,
            @PathVariable UUID hero,
            @Valid @RequestBody CastSpellRequest body) {
        attempts.count("rolls of " + me.id(), ROLLS_OF_ONE_ACCOUNT);
        castSpell.execute(new CampaignId(campaign), me.id(), new CreatureId(hero), body.toWish());
    }

    @GetMapping("/beasts")
    @Operation(operationId = "listBeasts", summary = "The animals of the books, to turn into one or to go with one")
    @ApiResponse(responseCode = "200")
    List<BeastView> beasts(
            @AuthenticationPrincipal SignedInAccount me,
            @PathVariable UUID campaign,
            @RequestParam(defaultValue = "") @Size(max = 200) String text,
            @Parameter(description = "The most challenging that it can be") @RequestParam(required = false)
                    Double upTo) {
        var words = WORD.matcher(text)
                .results()
                .map(MatchResult::group)
                .limit(MAX_WORDS)
                .toList();
        return turnInto
                .look(new CampaignId(campaign), me.id(), words, Objects.requireNonNullElse(upTo, ANY_CHALLENGE))
                .stream()
                .map(BeastView::of)
                .toList();
    }

    @PutMapping("/{hero}/form")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(operationId = "turnInto", summary = "Turn into an animal. It costs one of the times that they can do it")
    void turnInto(
            @AuthenticationPrincipal SignedInAccount me,
            @PathVariable UUID campaign,
            @PathVariable UUID hero,
            @Valid @RequestBody FormRequest body) {
        turnInto.execute(new CampaignId(campaign), me.id(), new CreatureId(hero), new EntryId(body.beast()));
    }

    @DeleteMapping("/{hero}/form")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(operationId = "comeBack", summary = "Be themself again")
    void comeBack(@AuthenticationPrincipal SignedInAccount me, @PathVariable UUID campaign, @PathVariable UUID hero) {
        turnInto.comeBack(new CampaignId(campaign), me.id(), new CreatureId(hero));
    }

    @PostMapping("/{hero}/companions")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(
            operationId = "bringCompanion",
            summary = "Somebody goes with them. If they are on the table, it appears at their side."
                    + " The players only bring animals of the books")
    void bring(
            @AuthenticationPrincipal SignedInAccount me,
            @PathVariable UUID campaign,
            @PathVariable UUID hero,
            @Valid @RequestBody CompanionRequest body) {
        turnInto.bring(
                new CampaignId(campaign),
                me.id(),
                new CreatureId(hero),
                new CreatureId(body.id()),
                new EntryId(body.entry()),
                Objects.requireNonNullElse(body.name(), ""));
    }

    @DeleteMapping("/{hero}/companions/{companion}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(operationId = "sendCompanionAway", summary = "It does not go with them any more, and leaves the maps")
    void sendAway(
            @AuthenticationPrincipal SignedInAccount me,
            @PathVariable UUID campaign,
            @PathVariable UUID hero,
            @PathVariable UUID companion) {
        turnInto.sendAway(new CampaignId(campaign), me.id(), new CreatureId(hero), new CreatureId(companion));
    }

    record PlayHeroRequest(
            @Schema(
                    description = "By the key of each resource, all that has been used. Everybody has turn/action,"
                            + " turn/bonus-action and turn/reaction, which come back when their turn begins")
            @Size(max = 100)
            Map<@NotNull @Size(max = 200) String, @NotNull Integer> used,

            @Schema(description = "By the level of the spells") @Size(max = 9)
            Map<@NotNull Integer, @NotNull Integer> slots,

            Integer pactSlots,

            @Schema(description = "By their sides") @Size(max = 6)
            Map<@NotNull Integer, @NotNull Integer> hitDice,

            @Valid DeathSavesView deathSaves,
            Boolean inspired,

            @Schema(description = "With an empty name, they are not thinking about any spell") @Valid
            ConcentrationView concentration) {

        Changes toChanges() {
            return new Changes(
                    Objects.requireNonNullElse(used, Map.of()),
                    Objects.requireNonNullElse(slots, Map.of()),
                    Optional.ofNullable(pactSlots),
                    Objects.requireNonNullElse(hitDice, Map.of()),
                    Optional.ofNullable(deathSaves).map(DeathSavesView::toSaves),
                    Optional.ofNullable(inspired),
                    Optional.ofNullable(concentration)
                            .map(it -> Optional.of(it.toConcentration())
                                    .filter(some -> !some.name().isBlank())));
        }
    }

    record RestRequest(
            @Schema(requiredMode = RequiredMode.REQUIRED) @NotNull
            Rest kind) {}

    record HeroRollRequest(
            @Schema(requiredMode = RequiredMode.REQUIRED, description = "The web chooses it, so repeating it is safe")
            @NotNull
            UUID id,

            @Schema(
                    requiredMode = RequiredMode.REQUIRED,
                    description = "With DAMAGE, it is the one of an attack or of a spell, also when it heals."
                            + " With EFFECT, a resource or an extra")
            @NotNull
            RollKind kind,

            @Schema(
                    requiredMode = RequiredMode.REQUIRED,
                    description = "Which ability, which skill, the key of the attack, of the spell or of the resource,"
                            + " or the sides of a hit die. Empty when there is only one")
            @NotNull
            @Size(max = 700)
            String key,

            @Schema(requiredMode = RequiredMode.REQUIRED, description = "Besides the ones that the sheet already has")
            @NotNull
            Edge edge,

            @Schema(description = "Something else to add this time")
            Integer bonus,

            UUID target,
            @Schema(description = "Twice the dice") Boolean critical,
            @Schema(description = "With the weapon in both") Boolean twoHands,

            @Schema(description = "The features that are added to the damage, by their names") @Size(max = 10)
            List<@NotNull @Size(max = 120) String> extras,

            @Schema(description = "The level of the slot that has paid for the spell")
            Integer slot,

            @Schema(description = "What the real dice add up to in each piece, without its number") @Size(max = 12)
            List<@NotNull Integer> byHand,

            @Schema(description = "Only the DM can do it") Boolean secret) {

        RollForHero.Wish toWish() {
            return new RollForHero.Wish(
                    new RollId(id),
                    kind,
                    key,
                    edge,
                    Objects.requireNonNullElse(bonus, 0),
                    Optional.ofNullable(target).map(TokenId::new),
                    Boolean.TRUE.equals(critical),
                    Boolean.TRUE.equals(twoHands),
                    Objects.requireNonNullElse(extras, List.of()),
                    Objects.requireNonNullElse(slot, 0),
                    Objects.requireNonNullElse(byHand, List.of()),
                    Boolean.TRUE.equals(secret));
        }
    }

    record CastSpellRequest(
            @Schema(requiredMode = RequiredMode.REQUIRED, description = "Of the roll. The web chooses it") @NotNull
            UUID id,

            @Schema(requiredMode = RequiredMode.REQUIRED, description = "The key that it has in the sheet")
            @NotNull
            @Size(max = 700)
            String spell,

            @Schema(requiredMode = RequiredMode.REQUIRED, enumAsRef = true) @NotNull
            Payment payment,

            @Schema(description = "The level of the slot") Integer slot,

            @Schema(requiredMode = RequiredMode.REQUIRED) @NotNull
            Edge edge,

            Integer bonus,
            UUID target,
            @Size(max = 12) List<@NotNull Integer> byHand,
            @Schema(description = "Only the DM can do it") Boolean secret) {

        CastSpell.Wish toWish() {
            return new CastSpell.Wish(
                    new RollId(id),
                    spell,
                    payment,
                    Objects.requireNonNullElse(slot, 0),
                    edge,
                    Objects.requireNonNullElse(bonus, 0),
                    Optional.ofNullable(target).map(TokenId::new),
                    Objects.requireNonNullElse(byHand, List.of()),
                    Boolean.TRUE.equals(secret));
        }
    }

    record FormRequest(
            @Schema(requiredMode = RequiredMode.REQUIRED) @NotNull
            UUID beast) {}

    record CompanionRequest(
            @Schema(requiredMode = RequiredMode.REQUIRED, description = "Of the new character. The web chooses it")
            @NotNull
            UUID id,

            @Schema(requiredMode = RequiredMode.REQUIRED, description = "Which monster it is") @NotNull
            UUID entry,

            @Schema(description = "When it is not only what it is") @Size(max = 200)
            String name) {}

    record BeastView(
            @Schema(requiredMode = RequiredMode.REQUIRED) UUID id,
            @Schema(requiredMode = RequiredMode.REQUIRED) String name,
            @Schema(requiredMode = RequiredMode.REQUIRED) EmblemView emblem,
            @Schema(requiredMode = RequiredMode.REQUIRED) String challenge,
            @Schema(requiredMode = RequiredMode.REQUIRED) int hitPoints,
            @Schema(requiredMode = RequiredMode.REQUIRED) int armorClass,
            @Schema(requiredMode = RequiredMode.REQUIRED) String speed) {

        static BeastView of(Beast it) {
            return new BeastView(
                    it.id().value(),
                    it.name(),
                    EmblemView.of(it.emblem()),
                    it.challenge(),
                    it.hitPoints(),
                    it.armorClass(),
                    it.speed());
        }
    }
}
