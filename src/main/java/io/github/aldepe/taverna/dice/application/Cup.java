package io.github.aldepe.taverna.dice.application;

import io.github.aldepe.taverna.dice.DiceTray.Piece;
import io.github.aldepe.taverna.dice.DiceTray.Throw;
import io.github.aldepe.taverna.dice.Evening;
import io.github.aldepe.taverna.dice.QuietDice;
import io.github.aldepe.taverna.dice.domain.Against;
import io.github.aldepe.taverna.dice.domain.Aim;
import io.github.aldepe.taverna.dice.domain.DiceProblem;
import io.github.aldepe.taverna.dice.domain.Roll;
import io.github.aldepe.taverna.dice.domain.RolledPiece;
import io.github.aldepe.taverna.rulebook.Outcome;
import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.shared.Helper;
import io.github.aldepe.taverna.shared.RefusedException;
import java.time.Clock;
import java.util.List;
import java.util.Optional;
import java.util.stream.IntStream;

/** Rolls the dice, writes it down and tells it. The server does it, so that nobody can choose what comes out. */
@Helper
final class Cup {

    private final RollRepositoryPort rolls;
    private final QuietDice random;
    private final Wardrobe wardrobe;
    private final Evening evening;
    private final RollEventsPort events;
    private final Clock clock;

    Cup(
            RollRepositoryPort rolls,
            QuietDice random,
            Wardrobe wardrobe,
            Evening evening,
            RollEventsPort events,
            Clock clock) {
        this.rolls = rolls;
        this.random = random;
        this.wardrobe = wardrobe;
        this.evening = evening;
        this.events = events;
        this.clock = clock;
    }

    record Result(Roll roll, boolean again) {}

    Result roll(CampaignId campaign, AccountId who, Throw what) {
        var before = rolls.find(what.id());
        if (before.isPresent()) {
            var same = before.get();
            if (!same.by().equals(who) || !same.campaign().equals(campaign)) {
                throw new RefusedException(DiceProblem.ROLL_NOT_VALID);
            }
            return new Result(same, true);
        }
        var roll = thrown(campaign, who, what);
        rolls.add(roll);
        events.rolled(roll);
        return new Result(roll, false);
    }

    private Roll thrown(CampaignId campaign, AccountId who, Throw what) {
        var purpose = what.purpose();
        var roll = new Roll(
                what.id(),
                campaign,
                evening.of(campaign),
                who,
                what.creature(),
                what.name(),
                purpose.kind(),
                purpose.key(),
                purpose.label(),
                pieces(what.pieces(), what.byHand()),
                what.edge(),
                what.secrecy(),
                !what.byHand().isEmpty(),
                wardrobe.enamelOf(who),
                Optional.empty(),
                what.against().map(it -> new Against(it.ability(), it.difficulty(), it.half())),
                what.request(),
                clock.instant());
        return what.aim()
                .map(aim -> new Aim(
                        aim.token(),
                        aim.name(),
                        aim.armorClass()
                                .flatMap(armor -> roll.natural()
                                        .map(natural -> Outcome.of(natural, roll.total(), armor, aim.criticalFrom()))),
                        Optional.empty()))
                .map(roll::aimedAt)
                .orElse(roll);
    }

    /** With real dice, there has to be a sum for each piece. */
    private List<RolledPiece> pieces(List<Piece> pieces, List<Integer> byHand) {
        if (byHand.isEmpty()) {
            return pieces.stream()
                    .map(it -> RolledPiece.rolled(it.type(), it.formula(), random::roll))
                    .toList();
        }
        if (byHand.size() != pieces.size()) {
            throw new RefusedException(DiceProblem.BY_HAND_NOT_VALID);
        }
        return IntStream.range(0, pieces.size())
                .mapToObj(i ->
                        RolledPiece.byHand(pieces.get(i).type(), pieces.get(i).formula(), byHand.get(i)))
                .toList();
    }
}
