package io.github.aldepe.taverna.tabletop.application;

import io.github.aldepe.taverna.campaigns.CampaignSeats;
import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.shared.RefusedException;
import io.github.aldepe.taverna.shared.UseCase;
import io.github.aldepe.taverna.tabletop.application.HandsPort.Hand;
import io.github.aldepe.taverna.tabletop.domain.MapId;
import io.github.aldepe.taverna.tabletop.domain.Point;
import io.github.aldepe.taverna.tabletop.domain.TableEvent.TokenChanged;
import io.github.aldepe.taverna.tabletop.domain.TableEvent.TokenLetGo;
import io.github.aldepe.taverna.tabletop.domain.TabletopProblem;
import io.github.aldepe.taverna.tabletop.domain.TokenId;
import java.time.Clock;
import java.util.Optional;

/** Puts a token down in another place, and lets go of it. */
@UseCase
public class MoveToken {

    private final Desk desk;
    private final TokenRepositoryPort tokens;
    private final HandsPort hands;
    private final TableEventsPort events;

    public MoveToken(
            CampaignSeats seats,
            GameTableRepositoryPort tables,
            BattleMapRepositoryPort maps,
            TokenRepositoryPort tokens,
            HandsPort hands,
            TableEventsPort events,
            Clock clock) {
        this.desk = new Desk(seats, tables, maps, clock);
        this.tokens = tokens;
        this.hands = hands;
        this.events = events;
    }

    /** The version only matters to whoever did not have it in the hand, as when it is moved with the keyboard. */
    public void execute(CampaignId campaign, MapId id, Hand who, TokenId which, Point to, int version) {
        var turn = desk.turnOf(campaign, who.account());
        var map = turn.open(id);
        var token = Desk.tokenOn(map, which, turn.viewer(), tokens);
        Desk.mustObey(token, turn.viewer());
        var holding = hands.holding(which);
        if (holding.isPresent()) {
            if (!holding.get().hand().equals(who)) {
                throw new RefusedException(TabletopProblem.TOKEN_IN_ANOTHER_HAND);
            }
        } else {
            Desk.mustBeVersion(token, version);
        }
        var saved = tokens.save(token.movedTo(map.map().inside(to)));
        events.publish(new TokenChanged(map, turn.stamp(), who.account(), Optional.of(token), saved));
        if (holding.isPresent()) {
            hands.letGo(which);
            events.publish(new TokenLetGo(map, saved));
        }
    }
}
