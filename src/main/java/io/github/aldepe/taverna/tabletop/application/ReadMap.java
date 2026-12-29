package io.github.aldepe.taverna.tabletop.application;

import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.shared.UseCase;
import io.github.aldepe.taverna.tabletop.domain.MapContents;
import io.github.aldepe.taverna.tabletop.domain.MapId;

/** A map with everything that this person can see on it. */
@UseCase
public class ReadMap {

    private final Desk desk;
    private final GameTableRepositoryPort tables;
    private final TokenRepositoryPort tokens;
    private final DrawingRepositoryPort drawings;

    ReadMap(Desk desk, GameTableRepositoryPort tables, TokenRepositoryPort tokens, DrawingRepositoryPort drawings) {
        this.desk = desk;
        this.tables = tables;
        this.tokens = tokens;
        this.drawings = drawings;
    }

    public MapContents execute(CampaignId campaign, MapId id, AccountId who) {
        var viewer = desk.member(campaign, who);
        // The stamp goes first. A change that slips in after it is told again, and that does no harm.
        var stamp = tables.read(campaign).stamp();
        var map = desk.open(campaign, id, viewer);
        return new MapContents(map, tokens.on(id), drawings.on(id), stamp).seenBy(viewer);
    }
}
