package io.github.aldepe.taverna.dice.infrastructure.view;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonInclude.Include;
import io.github.aldepe.taverna.dice.domain.Against;
import io.github.aldepe.taverna.dice.domain.Aim;
import io.github.aldepe.taverna.dice.domain.Die;
import io.github.aldepe.taverna.dice.domain.RolledPiece;
import io.github.aldepe.taverna.dice.domain.SeenRoll;
import io.github.aldepe.taverna.rulebook.Ability;
import io.github.aldepe.taverna.rulebook.Edge;
import io.github.aldepe.taverna.rulebook.Outcome;
import io.github.aldepe.taverna.rulebook.Portion;
import io.github.aldepe.taverna.rulebook.RollKind;
import io.github.aldepe.taverna.shared.CreatureId;
import io.github.aldepe.taverna.shared.Enamel;
import io.github.aldepe.taverna.shared.Secrecy;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema.RequiredMode;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

@JsonInclude(Include.NON_NULL)
@Schema(description = "Something that somebody has rolled, as whoever receives it can see it")
public record RollView(
        @Schema(requiredMode = RequiredMode.REQUIRED) UUID id,

        @Schema(requiredMode = RequiredMode.REQUIRED, description = "The account that has rolled")
        UUID by,

        @Schema(description = "For whom, when it is not only some dice")
        UUID creature,

        @Schema(requiredMode = RequiredMode.REQUIRED, description = "Who has rolled. Empty when it is not known")
        String name,

        @Schema(requiredMode = RequiredMode.REQUIRED, enumAsRef = true)
        RollKind kind,

        @Schema(description = "Which ability, which skill or which saving throw")
        String key,

        @Schema(description = "The name of the weapon, of the spell or of whatever it is")
        String label,

        @Schema(requiredMode = RequiredMode.REQUIRED, description = "What has been thrown")
        List<String> formulas,

        @Schema(requiredMode = RequiredMode.REQUIRED, description = "Only the DM knows what has come out")
        boolean covered,

        @Schema(description = "Missing when it is covered") List<PieceView> pieces,
        Integer total,

        @Schema(description = "What the die of twenty says by itself")
        Integer natural,

        @Schema(requiredMode = RequiredMode.REQUIRED, enumAsRef = true)
        Edge edge,

        @Schema(requiredMode = RequiredMode.REQUIRED, enumAsRef = true)
        Secrecy secrecy,

        @Schema(requiredMode = RequiredMode.REQUIRED, description = "With real dice")
        boolean byHand,

        @Schema(requiredMode = RequiredMode.REQUIRED, description = "The colour of the dice of whoever has rolled")
        Enamel enamel,

        @Schema(description = "Missing when it is against nobody")
        AimView aim,

        @Schema(description = "Only for the DM and for whoever has rolled")
        AgainstView against,

        @Schema(description = "What the DM had asked for") UUID request,
        @Schema(requiredMode = RequiredMode.REQUIRED) Instant at) {

    @JsonInclude(Include.NON_NULL)
    @Schema(name = "RolledPieceView")
    public record PieceView(
            @Schema(description = "Of damage, in words") String type,

            @Schema(
                    requiredMode = RequiredMode.REQUIRED,
                    description = "Empty with real dice, unless it is only a die of twenty")
            List<DieView> dice,

            @Schema(requiredMode = RequiredMode.REQUIRED, description = "What is added to the dice")
            int bonus,

            @Schema(requiredMode = RequiredMode.REQUIRED) int total) {

        static PieceView of(RolledPiece piece) {
            return new PieceView(
                    piece.type().isEmpty() ? null : piece.type(),
                    piece.dice().stream().map(DieView::of).toList(),
                    piece.formula().bonus(),
                    piece.total());
        }
    }

    @JsonInclude(Include.NON_NULL)
    public record DieView(
            @Schema(requiredMode = RequiredMode.REQUIRED) int sides,
            @Schema(requiredMode = RequiredMode.REQUIRED) int value,

            @Schema(description = "It does not count, because there was a better one or a worse one")
            Boolean dropped,

            @Schema(description = "It is taken away") Boolean minus) {

        static DieView of(Die die) {
            return new DieView(die.sides(), die.value(), die.kept() ? null : true, die.minus() ? true : null);
        }
    }

    @JsonInclude(Include.NON_NULL)
    public record AimView(
            @Schema(requiredMode = RequiredMode.REQUIRED) UUID token,
            @Schema(requiredMode = RequiredMode.REQUIRED) String name,

            @Schema(enumAsRef = true, description = "Only for an attack")
            Outcome outcome,

            @Schema(requiredMode = RequiredMode.REQUIRED, description = "Somebody has decided about the damage")
            boolean settled,

            @Schema(enumAsRef = true, description = "How much of it. Only for the DM and for whoever has rolled")
            Portion portion) {

        static AimView of(Aim aim, boolean settled) {
            return new AimView(
                    aim.token().value(),
                    aim.name(),
                    aim.outcome().orElse(null),
                    settled,
                    aim.portion().orElse(null));
        }
    }

    public record AgainstView(
            @Schema(requiredMode = RequiredMode.REQUIRED) Ability save,
            @Schema(requiredMode = RequiredMode.REQUIRED) int difficulty,

            @Schema(requiredMode = RequiredMode.REQUIRED, description = "Whoever resists gets half of the damage")
            boolean half) {

        static AgainstView of(Against against) {
            return new AgainstView(against.ability(), against.difficulty(), against.half());
        }
    }

    public static RollView of(SeenRoll roll) {
        var heading = roll.heading();
        return new RollView(
                heading.id().value(),
                heading.by().value(),
                heading.creature().map(CreatureId::value).orElse(null),
                heading.name(),
                heading.kind(),
                heading.key().isEmpty() ? null : heading.key(),
                heading.label().isEmpty() ? null : heading.label(),
                roll.formulas(),
                roll.covered(),
                roll.covered()
                        ? null
                        : roll.pieces().stream().map(PieceView::of).toList(),
                roll.total().orElse(null),
                roll.natural().orElse(null),
                heading.edge(),
                heading.secrecy(),
                heading.byHand(),
                heading.enamel(),
                roll.aim().map(aim -> AimView.of(aim, roll.settled())).orElse(null),
                roll.against().map(AgainstView::of).orElse(null),
                heading.request().orElse(null),
                heading.at());
    }
}
