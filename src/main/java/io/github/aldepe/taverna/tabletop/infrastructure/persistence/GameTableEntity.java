package io.github.aldepe.taverna.tabletop.infrastructure.persistence;

import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.tabletop.domain.GameTable;
import io.github.aldepe.taverna.tabletop.domain.MapId;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.util.Optional;
import java.util.UUID;

@Entity
@Table(name = "game_table")
class GameTableEntity {

    @Id
    @Column(name = "campaign_id")
    private UUID campaignId;

    @Column(name = "map_id")
    private UUID mapId;

    @Column(name = "players_draw", nullable = false)
    private boolean playersDraw;

    @Column(nullable = false)
    private long stamp;

    /** For Hibernate. */
    protected GameTableEntity() {}

    void edit(GameTable table) {
        this.mapId = table.map().map(MapId::value).orElse(null);
        this.playersDraw = table.playersDraw();
        this.stamp = table.stamp();
    }

    GameTable toTable() {
        return new GameTable(
                new CampaignId(campaignId), Optional.ofNullable(mapId).map(MapId::new), playersDraw, stamp);
    }
}
