package io.github.aldepe.taverna.dice.infrastructure.rest;

import io.github.aldepe.taverna.dice.application.ChooseDice;
import io.github.aldepe.taverna.dice.application.ReadRolls;
import io.github.aldepe.taverna.dice.application.RollDice;
import io.github.aldepe.taverna.dice.domain.Tally;
import io.github.aldepe.taverna.dice.infrastructure.view.RollView;
import io.github.aldepe.taverna.identity.SignedInAccount;
import io.github.aldepe.taverna.platform.AttemptLimiter;
import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.shared.Enamel;
import io.github.aldepe.taverna.shared.PageId;
import io.github.aldepe.taverna.shared.RollId;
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
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping(path = "/api/v1", produces = MediaType.APPLICATION_JSON_VALUE)
@Tag(name = "dice")
@ApiResponse(
        responseCode = "4XX",
        description = "A rule does not allow it",
        content =
                @Content(
                        mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                        schema = @Schema(implementation = DiceProblemResponse.class)))
class DiceController {

    /** In a quarter of an hour. Nobody can throw dice so quickly and look at them. */
    static final int ROLLS_OF_ONE_ACCOUNT = 1000;

    private final RollDice rollDice;
    private final ReadRolls readRolls;
    private final ChooseDice chooseDice;
    private final AttemptLimiter attempts;
    private final Clock clock;

    DiceController(
            RollDice rollDice, ReadRolls readRolls, ChooseDice chooseDice, AttemptLimiter attempts, Clock clock) {
        this.rollDice = rollDice;
        this.readRolls = readRolls;
        this.chooseDice = chooseDice;
        this.attempts = attempts;
        this.clock = clock;
    }

    @PostMapping("/campaigns/{campaign}/rolls")
    @Operation(operationId = "rollDice", summary = "Roll some loose dice. Only the DM can do it in secret")
    @ApiResponse(responseCode = "200")
    RollView roll(
            @AuthenticationPrincipal SignedInAccount me,
            @PathVariable UUID campaign,
            @Valid @RequestBody RollDiceRequest body) {
        attempts.count("rolls of " + me.id(), ROLLS_OF_ONE_ACCOUNT);
        return RollView.of(rollDice.execute(
                new CampaignId(campaign),
                me.id(),
                new RollId(body.id()),
                body.formula(),
                Objects.requireNonNullElse(body.label(), ""),
                body.secret(),
                Optional.ofNullable(body.byHand())));
    }

    @GetMapping("/campaigns/{campaign}/rolls")
    @Operation(
            operationId = "listRolls",
            summary = "What has been rolled, the newest first. Each one gets what they saw")
    @ApiResponse(responseCode = "200")
    List<RollView> list(
            @AuthenticationPrincipal SignedInAccount me,
            @PathVariable UUID campaign,
            @Parameter(description = "Only the ones that are older than this") @RequestParam(required = false)
                    Instant before,
            @RequestParam(defaultValue = "50") int limit) {
        var moment = Optional.ofNullable(before).orElseGet(() -> clock.instant().plusSeconds(1));
        return readRolls.last(new CampaignId(campaign), me.id(), moment, limit).stream()
                .map(RollView::of)
                .toList();
    }

    @GetMapping("/campaigns/{campaign}/rolls/evenings/{session}")
    @Operation(
            operationId = "countEvening",
            summary =
                    "How each person has done with the dice of twenty in a session. Only with what everybody has seen")
    @ApiResponse(responseCode = "200")
    List<TallyResponse> evening(
            @AuthenticationPrincipal SignedInAccount me, @PathVariable UUID campaign, @PathVariable UUID session) {
        return readRolls.evening(new CampaignId(campaign), me.id(), new PageId(session)).stream()
                .map(TallyResponse::of)
                .toList();
    }

    @GetMapping("/account/dice")
    @Operation(operationId = "getDice", summary = "The colour of the dice of whoever asks")
    @ApiResponse(responseCode = "200")
    DiceResponse dice(@AuthenticationPrincipal SignedInAccount me) {
        return new DiceResponse(chooseDice.read(me.id()));
    }

    @PutMapping("/account/dice")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(operationId = "chooseDice", summary = "Change it. The others see it from the next roll")
    void choose(@AuthenticationPrincipal SignedInAccount me, @Valid @RequestBody DiceResponse body) {
        chooseDice.execute(me.id(), body.enamel());
    }

    record RollDiceRequest(
            @Schema(requiredMode = RequiredMode.REQUIRED, description = "The web chooses it, so repeating it is safe")
            @NotNull
            UUID id,

            @Schema(requiredMode = RequiredMode.REQUIRED, description = "Such as 2d6+3 or 2d20kh1")
            @NotNull
            @Size(max = 200)
            String formula,

            @Schema(description = "What it is for") @Size(max = 200)
            String label,

            @Schema(requiredMode = RequiredMode.REQUIRED) boolean secret,

            @Schema(description = "What the real dice add up to, without the number of the formula")
            Integer byHand) {}

    record TallyResponse(
            @Schema(requiredMode = RequiredMode.REQUIRED) UUID account,
            @Schema(requiredMode = RequiredMode.REQUIRED) int rolls,
            @Schema(requiredMode = RequiredMode.REQUIRED) int twenties,
            @Schema(requiredMode = RequiredMode.REQUIRED) int ones,
            @Schema(requiredMode = RequiredMode.REQUIRED) double average) {

        static TallyResponse of(Tally tally) {
            return new TallyResponse(
                    tally.account().value(), tally.rolls(), tally.twenties(), tally.ones(), tally.average());
        }
    }

    record DiceResponse(
            @Schema(requiredMode = RequiredMode.REQUIRED) @NotNull
            Enamel enamel) {}
}
