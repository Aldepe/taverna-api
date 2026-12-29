package io.github.aldepe.taverna.tabletop.application;

import io.github.aldepe.taverna.campaigns.CampaignSeats;
import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.shared.UseCase;
import io.github.aldepe.taverna.tabletop.domain.MapId;
import io.github.aldepe.taverna.tabletop.domain.TableEvent.TokenChanged;
import io.github.aldepe.taverna.tabletop.domain.TokenId;
import java.time.Clock;
import java.util.Optional;

/** Makes it look somewhere else. Whoever plays with a token can also do it. */
@UseCase
public class TurnToken {

    private final Desk desk;
    private final TokenRepositoryPort tokens;
    private final TableEventsPort events;

    public TurnToken(
            CampaignSeats seats,
            GameTableRepositoryPort tables,
            BattleMapRepositoryPort maps,
            TokenRepositoryPort tokens,
            TableEventsPort events,
            Clock clock) {
        this.desk = new Desk(seats, tables, maps, clock);
        this.tokens = tokens;
        this.events = events;
    }

    public void execute(CampaignId campaign, MapId id, AccountId who, TokenId which, int degrees, int version) {
        var turn = desk.turnOf(campaign, who);
        var map = turn.open(id);
        var token = Desk.tokenOn(map, which, turn.viewer(), tokens);
        Desk.mustObey(token, turn.viewer());
        Desk.mustBeVersion(token, version);
        var saved = tokens.save(token.turnedTo(degrees));
        events.publish(new TokenChanged(map, turn.stamp(), who, Optional.of(token), saved));
    }
}
