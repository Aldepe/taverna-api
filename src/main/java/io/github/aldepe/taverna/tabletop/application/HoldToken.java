package io.github.aldepe.taverna.tabletop.application;

import io.github.aldepe.taverna.campaigns.CampaignSeats;
import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.shared.RefusedException;
import io.github.aldepe.taverna.shared.UseCase;
import io.github.aldepe.taverna.tabletop.application.HandsPort.Hand;
import io.github.aldepe.taverna.tabletop.application.HandsPort.Held;
import io.github.aldepe.taverna.tabletop.domain.MapId;
import io.github.aldepe.taverna.tabletop.domain.Point;
import io.github.aldepe.taverna.tabletop.domain.TableEvent.TokenHeld;
import io.github.aldepe.taverna.tabletop.domain.TableEvent.TokenLetGo;
import io.github.aldepe.taverna.tabletop.domain.TabletopProblem;
import io.github.aldepe.taverna.tabletop.domain.TokenId;
import java.time.Clock;

/**
 * What happens between taking a token and putting it down. The others see it go by, and nothing is saved. Who can do it
 * is checked when they take it, so carrying it does not need the database.
 */
@UseCase
public class HoldToken {

    private final Desk desk;
    private final TokenRepositoryPort tokens;
    private final HandsPort hands;
    private final TableEventsPort events;

    public HoldToken(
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

    /** It waits for its turn like the changes, so that nothing about the token changes while it is being taken. */
    public void take(CampaignId campaign, MapId id, Hand who, TokenId which) {
        var turn = desk.turnOf(campaign, who.account());
        var viewer = turn.viewer();
        var map = turn.open(id);
        var token = Desk.tokenOn(map, which, viewer, tokens);
        Desk.mustObey(token, viewer);
        if (!hands.take(new Held(map, token, who, viewer))) {
            throw new RefusedException(TabletopProblem.TOKEN_IN_ANOTHER_HAND);
        }
        events.publish(new TokenHeld(map, who.account(), token, token.at()));
    }

    /** It arrives many times each second. If it is not in this hand any more, there is nothing to say. */
    public void carry(Hand who, TokenId which, Point to) {
        hands.stillHas(who, which)
                .ifPresent(held -> events.publish(new TokenHeld(
                        held.map(),
                        who.account(),
                        held.token(),
                        held.map().map().inside(to))));
    }

    /** It goes back to where it was. */
    public void letGo(Hand who, TokenId which) {
        hands.holding(which).filter(held -> held.hand().equals(who)).ifPresent(held -> {
            hands.letGo(which);
            events.publish(new TokenLetGo(held.map(), held.token()));
        });
    }

    /** The device has gone, with whatever it had in the hand. */
    public void letGoOfEverything(String device) {
        hands.letGoOf(device).forEach(held -> events.publish(new TokenLetGo(held.map(), held.token())));
    }
}
