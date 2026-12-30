package io.github.aldepe.taverna.dice.domain;

import io.github.aldepe.taverna.rulebook.Edge;
import io.github.aldepe.taverna.rulebook.RollKind;
import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.CreatureId;
import io.github.aldepe.taverna.shared.Enamel;
import io.github.aldepe.taverna.shared.RollId;
import io.github.aldepe.taverna.shared.Secrecy;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * A roll, as somebody gets to know it. This is what travels, and never the roll itself. When it is covered, there is only
 * what has been thrown, and not what has come out.
 */
public record SeenRoll(
        Heading heading,
        List<String> formulas,
        boolean covered,
        List<RolledPiece> pieces,
        Optional<Integer> total,
        Optional<Integer> natural,
        Optional<Aim> aim,
        boolean settled,
        Optional<Against> against) {

    /** Who has rolled and what for, which is not a secret for whoever gets it. */
    public record Heading(
            RollId id,
            AccountId by,
            Optional<CreatureId> creature,
            String name,
            RollKind kind,
            String key,
            String label,
            Edge edge,
            Secrecy secrecy,
            boolean byHand,
            Enamel enamel,
            Optional<UUID> request,
            Instant at) {}

    public SeenRoll {
        formulas = List.copyOf(formulas);
        pieces = List.copyOf(pieces);
    }
}
