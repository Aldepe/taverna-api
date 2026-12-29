package io.github.aldepe.taverna.tabletop.application;

import io.github.aldepe.taverna.campaigns.CampaignSeats;
import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.shared.UseCase;
import io.github.aldepe.taverna.tabletop.domain.MapId;
import io.github.aldepe.taverna.tabletop.domain.TableEvent.TokenGone;
import io.github.aldepe.taverna.tabletop.domain.TokenId;
import java.time.Clock;

/** The DM can take a token away even while somebody has it in the hand. */
@UseCase
public class RemoveToken {

    private final Desk desk;
    private final TokenRepositoryPort tokens;
    private final HandsPort hands;
    private final TableEventsPort events;

    public RemoveToken(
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

    public void execute(CampaignId campaign, MapId id, AccountId who, TokenId which) {
        var turn = desk.turnOfDm(campaign, who);
        var map = turn.open(id);
        var token = Desk.tokenOn(map, which, turn.viewer(), tokens);
        tokens.delete(which);
        hands.letGo(which);
        events.publish(new TokenGone(map, turn.stamp(), who, token));
    }
}
