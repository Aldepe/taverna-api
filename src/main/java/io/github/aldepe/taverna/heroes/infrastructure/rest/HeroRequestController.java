package io.github.aldepe.taverna.heroes.infrastructure.rest;

import io.github.aldepe.taverna.heroes.application.AskForRolls;
import io.github.aldepe.taverna.heroes.application.AskForRolls.Question;
import io.github.aldepe.taverna.heroes.application.RollForHero;
import io.github.aldepe.taverna.heroes.infrastructure.view.HeroRequestView;
import io.github.aldepe.taverna.heroes.infrastructure.view.HeroRequestView.DamageView;
import io.github.aldepe.taverna.identity.SignedInAccount;
import io.github.aldepe.taverna.platform.AttemptLimiter;
import io.github.aldepe.taverna.rulebook.Edge;
import io.github.aldepe.taverna.rulebook.RollKind;
import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.shared.CreatureId;
import io.github.aldepe.taverna.shared.RollId;
import io.github.aldepe.taverna.shared.TokenId;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema.RequiredMode;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** What the DM asks several to roll. The results arrive through the live connection. */
@RestController
@RequestMapping(path = "/api/v1/campaigns/{campaign}/roll-requests", produces = MediaType.APPLICATION_JSON_VALUE)
@Tag(name = "roll-requests")
@ApiResponse(
        responseCode = "4XX",
        description = "A rule does not allow it",
        content =
                @Content(
                        mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                        schema = @Schema(implementation = HeroProblemResponse.class)))
class HeroRequestController {

    private final AskForRolls askForRolls;
    private final RollForHero rollForHero;
    private final AttemptLimiter attempts;

    HeroRequestController(AskForRolls askForRolls, RollForHero rollForHero, AttemptLimiter attempts) {
        this.askForRolls = askForRolls;
        this.rollForHero = rollForHero;
        this.attempts = attempts;
    }

    @GetMapping
    @Operation(
            operationId = "listRollRequests",
            summary = "What the DM is waiting for. A player only gets what is for their characters")
    @ApiResponse(responseCode = "200")
    List<HeroRequestView> list(@AuthenticationPrincipal SignedInAccount me, @PathVariable UUID campaign) {
        return askForRolls.open(new CampaignId(campaign), me.id()).stream()
                .map(HeroRequestView::of)
                .toList();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(
            operationId = "askForRolls",
            summary = "Ask several to roll. The ones that nobody plays with roll at once. Only the DM")
    void ask(
            @AuthenticationPrincipal SignedInAccount me,
            @PathVariable UUID campaign,
            @Valid @RequestBody AskForRollsRequest body) {
        askForRolls.ask(new CampaignId(campaign), me.id(), body.toQuestion());
    }

    @DeleteMapping("/{request}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(operationId = "closeRollRequest", summary = "Whoever has not rolled does not have to. Only the DM")
    void close(@AuthenticationPrincipal SignedInAccount me, @PathVariable UUID campaign, @PathVariable UUID request) {
        askForRolls.close(new CampaignId(campaign), me.id(), request);
    }

    @PostMapping("/{request}/answers")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(operationId = "answerRollRequest", summary = "Roll what the DM has asked one of their characters for")
    void answer(
            @AuthenticationPrincipal SignedInAccount me,
            @PathVariable UUID campaign,
            @PathVariable UUID request,
            @Valid @RequestBody AnswerRollRequest body) {
        attempts.count("rolls of " + me.id(), HeroPlayController.ROLLS_OF_ONE_ACCOUNT);
        rollForHero.answer(
                new CampaignId(campaign),
                me.id(),
                new CreatureId(body.hero()),
                request,
                new RollId(body.id()),
                body.edge(),
                Objects.requireNonNullElse(body.bonus(), 0),
                Optional.ofNullable(body.byHand()).stream().toList());
    }

    record AskForRollsRequest(
            @Schema(requiredMode = RequiredMode.REQUIRED, description = "The web chooses it, so repeating it is safe")
            @NotNull
            UUID id,

            @Schema(requiredMode = RequiredMode.REQUIRED, description = "ABILITY, SKILL or SAVE") @NotNull
            RollKind kind,

            @Schema(requiredMode = RequiredMode.REQUIRED, description = "Which one") @NotNull @Size(max = 40)
            String key,

            @Schema(description = "What for") @Size(max = 120)
            String label,

            Integer difficulty,

            @Schema(requiredMode = RequiredMode.REQUIRED, description = "Only the DM sees what comes out")
            boolean blind,

            @Schema(description = "What is going to happen to the ones who do not pass") @Valid
            DamageView damage,

            @Schema(requiredMode = RequiredMode.REQUIRED) @NotNull @Size(max = 60)
            List<@NotNull UUID> characters,

            @Schema(requiredMode = RequiredMode.REQUIRED, description = "Of the map that the DM has open")
            @NotNull
            @Size(max = 60)
            List<@NotNull UUID> tokens) {

        Question toQuestion() {
            return new Question(
                    id,
                    kind,
                    key,
                    Objects.requireNonNullElse(label, ""),
                    Optional.ofNullable(difficulty),
                    blind,
                    Optional.ofNullable(damage).map(DamageView::toDamage),
                    characters.stream().map(CreatureId::new).toList(),
                    tokens.stream().map(TokenId::new).toList());
        }
    }

    record AnswerRollRequest(
            @Schema(requiredMode = RequiredMode.REQUIRED, description = "Of the roll. The web chooses it") @NotNull
            UUID id,

            @Schema(requiredMode = RequiredMode.REQUIRED) @NotNull
            UUID hero,

            @Schema(requiredMode = RequiredMode.REQUIRED) @NotNull
            Edge edge,

            Integer bonus,
            @Schema(description = "What the real die says") Integer byHand) {}
}
