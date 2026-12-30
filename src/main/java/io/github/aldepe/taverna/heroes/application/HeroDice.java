package io.github.aldepe.taverna.heroes.application;

import io.github.aldepe.taverna.dice.DiceTray;
import io.github.aldepe.taverna.dice.DiceTray.Against;
import io.github.aldepe.taverna.dice.DiceTray.Aim;
import io.github.aldepe.taverna.dice.DiceTray.Piece;
import io.github.aldepe.taverna.dice.DiceTray.Purpose;
import io.github.aldepe.taverna.dice.DiceTray.Throw;
import io.github.aldepe.taverna.dice.DiceTray.Thrown;
import io.github.aldepe.taverna.heroes.application.HeroDesk.Open;
import io.github.aldepe.taverna.heroes.domain.Toss;
import io.github.aldepe.taverna.rulebook.RollKind;
import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.shared.Helper;
import io.github.aldepe.taverna.shared.RollId;
import io.github.aldepe.taverna.shared.Secrecy;
import io.github.aldepe.taverna.shared.TokenId;
import io.github.aldepe.taverna.shared.Viewer;
import io.github.aldepe.taverna.tabletop.Figures;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Throws the dice of a character, with their name and against whoever they say. */
@Helper
final class HeroDice {

    private final Figures figures;
    private final DiceTray tray;

    HeroDice(Figures figures, DiceTray tray) {
        this.figures = figures;
        this.tray = tray;
    }

    /** What whoever rolls decides about it. With real dice, there is what each of the pieces adds up to. */
    record How(RollId id, Secrecy secrecy, List<Integer> byHand, Optional<TokenId> target, Optional<UUID> request) {}

    Thrown roll(CampaignId campaign, Viewer viewer, Open hero, Toss toss, How how) {
        return tray.roll(
                campaign,
                viewer.account(),
                new Throw(
                        how.id(),
                        Optional.of(hero.hero().id()),
                        hero.figure().look().name(),
                        new Purpose(toss.kind(), toss.key(), toss.label()),
                        toss.dice().stream()
                                .map(it -> new Piece(it.type(), it.formula()))
                                .toList(),
                        toss.edge(),
                        how.secrecy(),
                        how.byHand(),
                        how.target().map(target -> aim(campaign, viewer, toss, target)),
                        toss.against().map(it -> new Against(it.save(), it.number(), it.half())),
                        how.request()));
    }

    /** Only an attack needs to know how well somebody defends themself. */
    private Aim aim(CampaignId campaign, Viewer viewer, Toss toss, TokenId target) {
        var somebody = figures.target(campaign, viewer.account(), target);
        return new Aim(
                target,
                somebody.name(),
                somebody.armorClass().filter(armor -> toss.kind() == RollKind.ATTACK),
                toss.criticalFrom());
    }
}
