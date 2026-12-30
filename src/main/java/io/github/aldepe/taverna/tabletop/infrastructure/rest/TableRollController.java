package io.github.aldepe.taverna.tabletop.infrastructure.rest;

import io.github.aldepe.taverna.dice.DiceTray.Against;
import io.github.aldepe.taverna.dice.DiceTray.Piece;
import io.github.aldepe.taverna.dice.DiceTray.Purpose;
import io.github.aldepe.taverna.identity.SignedInAccount;
import io.github.aldepe.taverna.platform.AttemptLimiter;
import io.github.aldepe.taverna.rulebook.Ability;
import io.github.aldepe.taverna.rulebook.Edge;
import io.github.aldepe.taverna.rulebook.Formula;
import io.github.aldepe.taverna.rulebook.Portion;
import io.github.aldepe.taverna.rulebook.RollKind;
import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.shared.MapId;
import io.github.aldepe.taverna.shared.RefusedException;
import io.github.aldepe.taverna.shared.RollId;
import io.github.aldepe.taverna.shared.TokenId;
import io.github.aldepe.taverna.tabletop.application.RollForToken;
import io.github.aldepe.taverna.tabletop.application.RollForToken.Question;
import io.github.aldepe.taverna.tabletop.domain.TabletopProblem;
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
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** The dice arrive like all of them, through the live connection. */
@RestController
@RequestMapping(path = "/api/v1/campaigns/{campaign}", produces = MediaType.APPLICATION_JSON_VALUE)
@Tag(name = "table")
@ApiResponse(
        responseCode = "4XX",
        description = "A rule does not allow it",
        content =
                @Content(
                        mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                        schema = @Schema(implementation = TabletopProblemResponse.class)))
class TableRollController {

    /** In a quarter of an hour. */
    static final int ROLLS_OF_ONE_ACCOUNT = 1000;

    private final RollForToken rollForToken;
    private final AttemptLimiter attempts;

    TableRollController(RollForToken rollForToken, AttemptLimiter attempts) {
        this.rollForToken = rollForToken;
        this.attempts = attempts;
    }

    @PostMapping("/maps/{map}/tokens/{token}/rolls")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(
            operationId = "rollForToken",
            summary = "Roll for a creature without a sheet, with the numbers of whoever asks."
                    + " The DM, and whoever plays with it")
    void roll(
            @AuthenticationPrincipal SignedInAccount me,
            @PathVariable UUID campaign,
            @PathVariable UUID map,
            @PathVariable UUID token,
            @Valid @RequestBody TokenRollRequest body) {
        attempts.count("rolls of " + me.id(), ROLLS_OF_ONE_ACCOUNT);
        rollForToken.execute(new CampaignId(campaign), new MapId(map), me.id(), new TokenId(token), body.toQuestion());
    }

    @PutMapping("/rolls/{roll}/portion")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(
            operationId = "settleRoll",
            summary = "How much of what somebody has rolled gets to whoever it was against."
                    + " The DM, and whoever plays with them")
    void settle(
            @AuthenticationPrincipal SignedInAccount me,
            @PathVariable UUID campaign,
            @PathVariable UUID roll,
            @Valid @RequestBody SettleRollRequest body) {
        rollForToken.settle(new CampaignId(campaign), me.id(), new RollId(roll), body.portion());
    }

    record TokenRollRequest(
            @Schema(requiredMode = RequiredMode.REQUIRED, description = "The web chooses it, so repeating it is safe")
            @NotNull
            UUID id,

            @Schema(requiredMode = RequiredMode.REQUIRED) @NotNull
            RollKind kind,

            @Schema(description = "Which ability, which skill or which saving throw") @Size(max = 40)
            String key,

            @Schema(description = "What the sheet calls it") @Size(max = 120)
            String label,

            @Schema(description = "What is added to a die of twenty. Without it, there have to be pieces")
            Integer bonus,

            @Size(max = 12) List<@NotNull @Valid PieceRequest> pieces,

            @Schema(requiredMode = RequiredMode.REQUIRED) @NotNull
            Edge edge,

            @Schema(requiredMode = RequiredMode.REQUIRED, description = "Twice the dice of each piece")
            boolean critical,

            @Schema(requiredMode = RequiredMode.REQUIRED) boolean secret,

            @Schema(description = "What the real dice add up to in each piece, without its number") @Size(max = 12)
            List<@NotNull Integer> byHand,

            @Schema(description = "Who it is against") UUID target,
            @Valid AgainstRequest against) {

        private static final int MOST_BONUS = 1000;

        Question toQuestion() {
            var dice = bonus == null
                    ? Objects.requireNonNullElse(pieces, List.<PieceRequest>of()).stream()
                            .map(piece -> piece.toPiece(critical))
                            .toList()
                    : List.of(new Piece("", Formula.d20(edge, Math.clamp(bonus, -MOST_BONUS, MOST_BONUS))));
            if (dice.isEmpty()) {
                throw new RefusedException(TabletopProblem.ROLL_NOT_VALID);
            }
            return new Question(
                    new RollId(id),
                    new Purpose(kind, Objects.requireNonNullElse(key, ""), Objects.requireNonNullElse(label, "")),
                    dice,
                    bonus == null ? Edge.NONE : edge,
                    secret,
                    Objects.requireNonNullElse(byHand, List.of()),
                    Optional.ofNullable(target).map(TokenId::new),
                    Optional.ofNullable(against).map(AgainstRequest::toAgainst));
        }
    }

    record PieceRequest(
            @Schema(description = "Of damage, in words") @Size(max = 40)
            String type,

            @Schema(requiredMode = RequiredMode.REQUIRED) @NotEmpty @Size(max = 200)
            String formula) {

        Piece toPiece(boolean critical) {
            var dice = Formula.parse(formula).orElseThrow(() -> new RefusedException(TabletopProblem.ROLL_NOT_VALID));
            return new Piece(Objects.requireNonNullElse(type, ""), critical ? dice.critical() : dice);
        }
    }

    record AgainstRequest(
            @Schema(requiredMode = RequiredMode.REQUIRED) @NotNull
            Ability save,

            @Schema(requiredMode = RequiredMode.REQUIRED) int difficulty,
            @Schema(requiredMode = RequiredMode.REQUIRED) boolean half) {

        Against toAgainst() {
            return new Against(save, difficulty, half);
        }
    }

    record SettleRollRequest(
            @Schema(requiredMode = RequiredMode.REQUIRED) @NotNull
            Portion portion) {}
}
