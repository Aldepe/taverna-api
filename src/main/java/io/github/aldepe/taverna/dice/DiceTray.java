package io.github.aldepe.taverna.dice;

import io.github.aldepe.taverna.rulebook.Ability;
import io.github.aldepe.taverna.rulebook.Edge;
import io.github.aldepe.taverna.rulebook.Formula;
import io.github.aldepe.taverna.rulebook.Outcome;
import io.github.aldepe.taverna.rulebook.Portion;
import io.github.aldepe.taverna.rulebook.RollKind;
import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.shared.CreatureId;
import io.github.aldepe.taverna.shared.RollId;
import io.github.aldepe.taverna.shared.Secrecy;
import io.github.aldepe.taverna.shared.TokenId;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * For the modules where somebody rolls for something. They have already looked at whether this person can do it. Everybody
 * who can see the roll is told inside the same transaction.
 */
public interface DiceTray {

    /** What it is for. The key is one of the words of the rules, such as STEALTH, and the label is the name of a thing. */
    record Purpose(RollKind kind, String key, String label) {

        public Purpose {
            Objects.requireNonNull(kind, "kind");
            Objects.requireNonNull(key, "key");
            Objects.requireNonNull(label, "label");
        }
    }

    /** Some of the dice. The damage can be of several types, and each of them goes apart. */
    record Piece(String type, Formula formula) {

        public Piece {
            Objects.requireNonNull(type, "type");
            Objects.requireNonNull(formula, "formula");
        }
    }

    /**
     * Who it is against. With an armour class, the tray says whether it has hit. The name is the one that the players know,
     * and the armour class never leaves the server.
     */
    record Aim(TokenId token, String name, Optional<Integer> armorClass, int criticalFrom) {}

    /** What whoever gets it has to roll, and whether that takes half of it away. */
    record Against(Ability ability, int difficulty, boolean half) {}

    /**
     * Whoever has chosen the identifier can send it twice, and it is only rolled once. With real dice, there is what each
     * piece adds up to without its bonus.
     */
    record Throw(
            RollId id,
            Optional<CreatureId> creature,
            String name,
            Purpose purpose,
            List<Piece> pieces,
            Edge edge,
            Secrecy secrecy,
            List<Integer> byHand,
            Optional<Aim> aim,
            Optional<Against> against,
            Optional<UUID> request) {

        public Throw {
            pieces = List.copyOf(pieces);
            byHand = List.copyOf(byHand);
        }
    }

    /** The natural is what the die of twenty says, without anything else. It is again when it had already been rolled. */
    record Thrown(RollId id, int total, Optional<Integer> natural, Optional<Outcome> outcome, boolean again) {}

    /** Something that has been rolled against somebody, and that has not got to them yet. */
    record Pending(RollKind kind, int total, TokenId token) {}

    Thrown roll(CampaignId campaign, AccountId who, Throw what);

    /** Empty when there is no such roll, when it is against nobody or when somebody has already decided about it. */
    Optional<Pending> pending(CampaignId campaign, RollId roll);

    void settle(CampaignId campaign, RollId roll, Portion portion);
}
