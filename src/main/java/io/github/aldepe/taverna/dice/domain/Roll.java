package io.github.aldepe.taverna.dice.domain;

import io.github.aldepe.taverna.rulebook.Edge;
import io.github.aldepe.taverna.rulebook.Portion;
import io.github.aldepe.taverna.rulebook.RollKind;
import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.shared.CreatureId;
import io.github.aldepe.taverna.shared.Enamel;
import io.github.aldepe.taverna.shared.PageId;
import io.github.aldepe.taverna.shared.RefusedException;
import io.github.aldepe.taverna.shared.RollId;
import io.github.aldepe.taverna.shared.Secrecy;
import io.github.aldepe.taverna.shared.Viewer;
import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * Something that somebody has rolled: who, what for, and what has come out. The name is the one that they had then. It is
 * never changed, except to write down how much of the damage got to somebody.
 */
public record Roll(
        RollId id,
        CampaignId campaign,
        Optional<PageId> evening,
        AccountId by,
        Optional<CreatureId> creature,
        String name,
        RollKind kind,
        String key,
        String label,
        List<RolledPiece> pieces,
        Edge edge,
        Secrecy secrecy,
        boolean byHand,
        Enamel enamel,
        Optional<Aim> aim,
        Optional<Against> against,
        Optional<UUID> request,
        Instant at) {

    public static final int MOST_PIECES = 12;

    private static final int LONGEST_NAME = 40;
    private static final int LONGEST_LABEL = 120;

    public Roll {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(campaign, "campaign");
        Objects.requireNonNull(evening, "evening");
        Objects.requireNonNull(by, "by");
        Objects.requireNonNull(creature, "creature");
        Objects.requireNonNull(kind, "kind");
        Objects.requireNonNull(edge, "edge");
        Objects.requireNonNull(secrecy, "secrecy");
        Objects.requireNonNull(enamel, "enamel");
        Objects.requireNonNull(aim, "aim");
        Objects.requireNonNull(against, "against");
        Objects.requireNonNull(request, "request");
        Objects.requireNonNull(at, "at");
        pieces = List.copyOf(pieces);
        if (pieces.isEmpty()
                || pieces.size() > MOST_PIECES
                || name.length() > LONGEST_NAME
                || key.length() > LONGEST_NAME
                || label.length() > LONGEST_LABEL) {
            throw new RefusedException(DiceProblem.ROLL_NOT_VALID);
        }
    }

    public int total() {
        return pieces.stream().mapToInt(RolledPiece::total).sum();
    }

    /** What the die of twenty says by itself, when it is the one that decides. */
    public Optional<Integer> natural() {
        return pieces.getFirst().natural();
    }

    public Roll settled(Portion portion) {
        return aimedAt(aim.orElseThrow().settled(portion));
    }

    public Roll aimedAt(Aim somebody) {
        return new Roll(
                id,
                campaign,
                evening,
                by,
                creature,
                name,
                kind,
                key,
                label,
                pieces,
                edge,
                secrecy,
                byHand,
                enamel,
                Optional.of(somebody),
                against,
                request,
                at);
    }

    /**
     * Whoever rolls blind knows what they have rolled for, and not what has come out. How hard it is to resist something
     * is only for whoever does it and for the DM, because it can be the secret of a monster.
     */
    public Optional<SeenRoll> seenBy(Viewer viewer) {
        var isTheirs = by.equals(viewer.account());
        var isKnown = switch (secrecy) {
            case EVERYBODY -> true;
            case ONLY_DM, BLIND -> viewer.dm() || isTheirs;
        };
        if (!isKnown) {
            return Optional.empty();
        }
        var isCovered = secrecy == Secrecy.BLIND && !viewer.dm();
        return Optional.of(isCovered ? covered() : open(viewer.dm() || isTheirs));
    }

    private SeenRoll covered() {
        return new SeenRoll(
                heading(),
                formulas(),
                true,
                List.of(),
                Optional.empty(),
                Optional.empty(),
                Optional.empty(),
                false,
                Optional.empty());
    }

    private SeenRoll open(boolean whole) {
        return new SeenRoll(
                heading(),
                formulas(),
                false,
                pieces,
                Optional.of(total()),
                natural(),
                aim.map(it -> whole ? it : it.withoutPortion()),
                aim.flatMap(Aim::portion).isPresent(),
                against.filter(it -> whole));
    }

    private SeenRoll.Heading heading() {
        return new SeenRoll.Heading(
                id, by, creature, name, kind, key, label, edge, secrecy, byHand, enamel, request, at);
    }

    private List<String> formulas() {
        return pieces.stream().map(piece -> piece.formula().text()).toList();
    }
}
