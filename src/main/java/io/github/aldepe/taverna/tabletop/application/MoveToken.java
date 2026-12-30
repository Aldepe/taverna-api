package io.github.aldepe.taverna.tabletop.application;

import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.shared.MapId;
import io.github.aldepe.taverna.shared.RefusedException;
import io.github.aldepe.taverna.shared.TokenId;
import io.github.aldepe.taverna.shared.UseCase;
import io.github.aldepe.taverna.shared.Viewer;
import io.github.aldepe.taverna.tabletop.application.HandsPort.Hand;
import io.github.aldepe.taverna.tabletop.domain.OpenMap;
import io.github.aldepe.taverna.tabletop.domain.Point;
import io.github.aldepe.taverna.tabletop.domain.TableEvent.TokenLetGo;
import io.github.aldepe.taverna.tabletop.domain.TabletopProblem;
import io.github.aldepe.taverna.tabletop.domain.Token;
import java.util.List;

/** Puts a token down in another place, and lets go of it. */
@UseCase
public class MoveToken {

    private final Desk desk;
    private final Pieces pieces;
    private final WallRepositoryPort walls;
    private final HandsPort hands;
    private final TableEventsPort events;

    MoveToken(Desk desk, Pieces pieces, WallRepositoryPort walls, HandsPort hands, TableEventsPort events) {
        this.desk = desk;
        this.pieces = pieces;
        this.walls = walls;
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
        var moved = map.place(token, to);
        pieces.save(turn, token, moved, wayOf(turn.viewer(), map, token, moved.at()));
        if (holding.isPresent()) {
            hands.letGo(which);
            events.publish(new TokenLetGo(map, moved));
        }
    }

    /**
     * Where the characters open the map as they go, taking one of them to a place is seeing what there is in it. So a
     * player can only do it by where they have been or can see.
     */
    private List<Point> wayOf(Viewer viewer, OpenMap map, Token token, Point to) {
        var fog = map.fog().filter(it -> it.eyes().isPresent()).filter(it -> token.hasAPlayer());
        if (fog.isEmpty()) {
            return List.of();
        }
        var inTheWay = walls.on(map.id());
        return viewer.dm()
                ? fog.get().wayOfDm(token, to, map.map(), inTheWay).orElse(List.of())
                : fog.get()
                        .wayOf(viewer.account(), token.at(), to, inTheWay)
                        .orElseThrow(() -> new RefusedException(TabletopProblem.NO_WAY_THERE));
    }
}
