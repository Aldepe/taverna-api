package io.github.aldepe.taverna.tabletop.infrastructure.persistence;

import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.shared.ImageId;
import io.github.aldepe.taverna.tabletop.domain.BattleMap;
import io.github.aldepe.taverna.tabletop.domain.Grid;
import io.github.aldepe.taverna.tabletop.domain.GridKind;
import io.github.aldepe.taverna.tabletop.domain.MapId;
import io.github.aldepe.taverna.tabletop.domain.Point;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "battle_map")
class BattleMapEntity {

    @Id
    private UUID id;

    @Column(name = "campaign_id", nullable = false, updatable = false)
    private UUID campaignId;

    @Column(nullable = false)
    private String name;

    @Column(name = "image_id", nullable = false, updatable = false)
    private UUID imageId;

    @Column(nullable = false, updatable = false)
    private int width;

    @Column(nullable = false, updatable = false)
    private int height;

    @Enumerated(EnumType.STRING)
    @Column(name = "grid_kind", nullable = false)
    private GridKind gridKind;

    @Column(name = "grid_size", nullable = false)
    private double gridSize;

    @Column(name = "grid_x", nullable = false)
    private double gridX;

    @Column(name = "grid_y", nullable = false)
    private double gridY;

    @Column(name = "grid_visible", nullable = false)
    private boolean gridVisible;

    @Column(name = "grid_metres", nullable = false)
    private double gridMetres;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Version
    private int version;

    /** For Hibernate. */
    protected BattleMapEntity() {}

    BattleMapEntity(BattleMap map) {
        this.id = map.id().value();
        this.campaignId = map.campaign().value();
        this.imageId = map.image().value();
        this.width = map.width();
        this.height = map.height();
        this.createdAt = map.createdAt();
        edit(map);
    }

    final void edit(BattleMap map) {
        this.name = map.name();
        this.gridKind = map.grid().kind();
        this.gridSize = map.grid().size();
        this.gridX = map.grid().start().x();
        this.gridY = map.grid().start().y();
        this.gridVisible = map.grid().visible();
        this.gridMetres = map.grid().metres();
    }

    boolean isVersion(int expected) {
        return version == expected;
    }

    BattleMap toMap() {
        var grid = new Grid(gridKind, gridSize, new Point(gridX, gridY), gridVisible, gridMetres);
        return new BattleMap(
                new MapId(id),
                new CampaignId(campaignId),
                name,
                new ImageId(imageId),
                width,
                height,
                grid,
                createdAt,
                version);
    }
}
