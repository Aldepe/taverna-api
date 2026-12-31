package io.github.aldepe.taverna.tabletop.application;

import io.github.aldepe.taverna.dice.DiceTray;
import io.github.aldepe.taverna.dice.DiceTray.Against;
import io.github.aldepe.taverna.dice.DiceTray.Aim;
import io.github.aldepe.taverna.dice.DiceTray.Piece;
import io.github.aldepe.taverna.dice.DiceTray.Purpose;
import io.github.aldepe.taverna.dice.DiceTray.Throw;
import io.github.aldepe.taverna.rulebook.Edge;
import io.github.aldepe.taverna.rulebook.Portion;
import io.github.aldepe.taverna.rulebook.RollKind;
import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.shared.MapId;
import io.github.aldepe.taverna.shared.RefusedException;
import io.github.aldepe.taverna.shared.RollId;
import io.github.aldepe.taverna.shared.Secrecy;
import io.github.aldepe.taverna.shared.TokenId;
import io.github.aldepe.taverna.shared.UseCase;
import io.github.aldepe.taverna.tabletop.domain.BlowId;
import io.github.aldepe.taverna.tabletop.domain.BlowKind;
import io.github.aldepe.taverna.tabletop.domain.TabletopProblem;
import java.util.List;
import java.util.Optional;

/**
 * What a creature without a sheet rolls. Its numbers come with the question: they are the ones that the DM reads in the
 * bestiary, or the ones that a player reads in the sheet of their wolf. Somebody hidden rolls without a name.
 */
@UseCase
public class RollForToken {

    private static final int USUAL_CRITICAL = 20;

    private final Desk desk;
    private final TokenRepositoryPort tokens;
    private final Blows blows;
    private final DiceTray tray;

    RollForToken(Desk desk, TokenRepositoryPort tokens, Blows blows, DiceTray tray) {
        this.desk = desk;
        this.tokens = tokens;
        this.blows = blows;
        this.tray = tray;
    }

    public record Question(
            RollId id,
            Purpose purpose,
            List<Piece> pieces,
            Edge edge,
            boolean secret,
            List<Integer> byHand,
            Optional<TokenId> target,
            Optional<Against> against) {}

    public void execute(CampaignId campaign, MapId id, AccountId who, TokenId which, Question what) {
        var viewer = desk.member(campaign, who);
        var map = desk.open(campaign, id, viewer);
        var token = tokens.find(which)
                .filter(it -> it.map().equals(id) && it.visibleTo(viewer))
                .orElseThrow(() -> new RefusedException(TabletopProblem.TOKEN_NOT_FOUND));
        if (!token.obeys(viewer) || what.secret() && !viewer.dm()) {
            throw new RefusedException(TabletopProblem.NOT_YOUR_TOKEN);
        }
        var aim = what.target()
                .map(target -> tokens.find(target)
                        .filter(it -> it.map().equals(map.id()) && it.visibleTo(viewer))
                        .map(it -> new Aim(
                                target,
                                it.creature().look().name(),
                                it.creature()
                                        .stats()
                                        .armorClass()
                                        .filter(armor -> what.purpose().kind() == RollKind.ATTACK),
                                USUAL_CRITICAL))
                        .orElseThrow(() -> new RefusedException(TabletopProblem.TOKEN_NOT_FOUND)));
        tray.roll(
                campaign,
                who,
                new Throw(
                        what.id(),
                        Optional.of(token.creature().id()).filter(it -> !token.isSecret()),
                        token.isSecret() ? "" : token.creature().look().name(),
                        what.purpose(),
                        what.pieces(),
                        what.edge(),
                        what.secret() ? Secrecy.ONLY_DM : Secrecy.EVERYBODY,
                        what.byHand(),
                        aim,
                        what.against(),
                        Optional.empty()));
    }

    /**
     * Somebody has rolled some damage, and whoever can touch the one who gets it says how much of it. The blow is known by
     * the roll, so it can be undone like any other, and doing it twice only hurts once.
     */
    public void settle(CampaignId campaign, AccountId who, RollId roll, Portion portion) {
        var turn = desk.turnOf(campaign, who);
        tray.pending(campaign, roll).ifPresent(pending -> {
            var token = tokens.find(pending.token())
                    .filter(it -> it.creature().campaign().equals(campaign));
            if (token.filter(it -> it.obeys(turn.viewer())).isEmpty()
                    && !turn.viewer().dm()) {
                throw new RefusedException(TabletopProblem.NOT_YOUR_TOKEN);
            }
            if (portion != Portion.NOTHING) {
                var creature = token.orElseThrow(() -> new RefusedException(TabletopProblem.TOKEN_NOT_FOUND))
                        .creature();
                blows.strike(
                        turn, creature, new BlowId(roll.value()), blowOf(pending.kind()), portion.of(pending.total()));
            }
            tray.settle(campaign, roll, portion);
        });
    }

    private static BlowKind blowOf(RollKind kind) {
        return switch (kind) {
            case HEALING -> BlowKind.HEAL;
            case TEMPORARY -> BlowKind.TEMPORARY;
            default -> BlowKind.HURT;
        };
    }
}
