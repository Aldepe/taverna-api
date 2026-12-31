package io.github.aldepe.taverna.tabletop.infrastructure.persistence;

import io.github.aldepe.taverna.shared.MapId;
import io.github.aldepe.taverna.tabletop.domain.Point;
import io.github.aldepe.taverna.tabletop.domain.Wall;
import io.github.aldepe.taverna.tabletop.domain.WallId;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.util.UUID;

@Entity
@Table(name = "wall")
class WallEntity {

    @Id
    private UUID id;

    @Column(name = "map_id", nullable = false, updatable = false)
    private UUID mapId;

    @Column(name = "from_x", nullable = false, updatable = false)
    private double fromX;

    @Column(name = "from_y", nullable = false, updatable = false)
    private double fromY;

    @Column(name = "to_x", nullable = false, updatable = false)
    private double toX;

    @Column(name = "to_y", nullable = false, updatable = false)
    private double toY;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, updatable = false)
    private Wall.Kind kind;

    @Column(nullable = false)
    private boolean open;

    /** For Hibernate. */
    protected WallEntity() {}

    WallEntity(Wall wall) {
        this.id = wall.id().value();
        this.mapId = wall.map().value();
        this.fromX = wall.from().x();
        this.fromY = wall.from().y();
        this.toX = wall.to().x();
        this.toY = wall.to().y();
        this.kind = wall.kind();
        this.open = wall.open();
    }

    void open(boolean now) {
        this.open = now;
    }

    Wall toWall() {
        return new Wall(new WallId(id), new MapId(mapId), new Point(fromX, fromY), new Point(toX, toY), kind, open);
    }
}
