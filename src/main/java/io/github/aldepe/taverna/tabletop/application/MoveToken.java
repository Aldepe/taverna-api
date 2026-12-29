package io.github.aldepe.taverna.tabletop.application;

import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.shared.RefusedException;
import io.github.aldepe.taverna.shared.UseCase;
import io.github.aldepe.taverna.tabletop.application.HandsPort.Hand;
import io.github.aldepe.taverna.tabletop.domain.MapId;
import io.github.aldepe.taverna.tabletop.domain.Point;
import io.github.aldepe.taverna.tabletop.domain.TableEvent.TokenLetGo;
import io.github.aldepe.taverna.tabletop.domain.TabletopProblem;
import io.github.aldepe.taverna.tabletop.domain.TokenId;

/** Puts a token down in another place, and lets go of it. */
@UseCase
public class MoveToken {

    private final Desk desk;
    private final Pieces pieces;
    private final HandsPort hands;
    private final TableEventsPort events;

    MoveToken(Desk desk, Pieces pieces, HandsPort hands, TableEventsPort events) {
        this.desk = desk;
        this.pieces = pieces;
        this.hands = hands;
        this.events = events;
    }

    /** The version only matters to whoever did not have it in the hand, as when it is moved with the keyboard. */
    public void execute(CampaignId campaign, MapId id, Hand who, TokenId which, Point to, int version) {
        var turn = desk.turnOf(campaign, who.account());
        var map = turn.open(id);
        var token = turn.ownTokenOn(map, which);
        var holding = hands.holding(which);
        if (holding.isPresent()) {
            if (!holding.get().hand().equals(who)) {
                throw new RefusedException(TabletopProblem.TOKEN_IN_ANOTHER_HAND);
            }
        } else {
            Desk.mustBeVersion(token.version(), version);
        }
        var moved = token.movedTo(map.map().inside(to));
        pieces.save(turn, token, moved);
        if (holding.isPresent()) {
            hands.letGo(which);
            events.publish(new TokenLetGo(map, moved));
        }
    }
}
