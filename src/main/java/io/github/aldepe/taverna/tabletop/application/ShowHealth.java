package io.github.aldepe.taverna.tabletop.application;

import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.shared.UseCase;
import io.github.aldepe.taverna.tabletop.domain.HealthRules;
import io.github.aldepe.taverna.tabletop.domain.TableEvent.HealthRulesChanged;
import io.github.aldepe.taverna.tabletop.domain.TableEvent.TableChanged;

/** How much the players see of the health of the enemies and of each other. The DM can change it at any moment. */
@UseCase
public class ShowHealth {

    private final Desk desk;
    private final TokenRepositoryPort tokens;
    private final TableEventsPort events;

    ShowHealth(Desk desk, TokenRepositoryPort tokens, TableEventsPort events) {
        this.desk = desk;
        this.tokens = tokens;
        this.events = events;
    }

    public void execute(CampaignId campaign, AccountId who, HealthRules rules) {
        var turn = desk.turnOfDm(campaign, who);
        var before = turn.table().healthRules();
        if (before.equals(rules)) {
            return;
        }
        var table = turn.change(it -> it.showingHealth(rules));
        events.publish(new TableChanged(table));
        table.map().map(turn::open).ifPresent(map -> {
            for (var token : tokens.on(map.id())) {
                events.publish(new HealthRulesChanged(map, table.stamp(), who, token, before, rules));
            }
        });
    }
}
