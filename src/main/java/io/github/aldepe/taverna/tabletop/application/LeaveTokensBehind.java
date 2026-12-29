package io.github.aldepe.taverna.tabletop.application;

import io.github.aldepe.taverna.campaigns.CampaignChanges;
import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.shared.UseCase;
import io.github.aldepe.taverna.tabletop.domain.OpenMap;
import io.github.aldepe.taverna.tabletop.domain.TableEvent.TokenChanged;
import java.time.Clock;
import java.util.Optional;

/** The tokens of somebody who leaves the campaign stay on the maps, and only the DM moves them. */
@UseCase
public class LeaveTokensBehind implements CampaignChanges {

    private final GameTableRepositoryPort tables;
    private final BattleMapRepositoryPort maps;
    private final TokenRepositoryPort tokens;
    private final HeldTokens heldTokens;
    private final TableEventsPort events;
    private final Clock clock;

    public LeaveTokensBehind(
            GameTableRepositoryPort tables,
            BattleMapRepositoryPort maps,
            TokenRepositoryPort tokens,
            HandsPort hands,
            TableEventsPort events,
            Clock clock) {
        this.tables = tables;
        this.maps = maps;
        this.tokens = tokens;
        this.heldTokens = new HeldTokens(hands, events);
        this.events = events;
        this.clock = clock;
    }

    @Override
    public void left(CampaignId campaign, AccountId account) {
        var table = tables.hold(campaign);
        for (var token : tokens.of(campaign, account)) {
            var map = new OpenMap(maps.find(campaign, token.map()).orElseThrow(), table.shows(token.map()));
            table = table.changedAt(clock.instant());
            var saved = tokens.save(token.withoutOwner());
            heldTokens.changed(map, saved);
            events.publish(new TokenChanged(map, table.stamp(), account, Optional.of(token), saved));
        }
        tables.save(table);
    }
}
