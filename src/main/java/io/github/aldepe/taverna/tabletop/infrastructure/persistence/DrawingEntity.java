package io.github.aldepe.taverna.tabletop.infrastructure.persistence;

import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.MapId;
import io.github.aldepe.taverna.tabletop.domain.Colour;
import io.github.aldepe.taverna.tabletop.domain.Drawing;
import io.github.aldepe.taverna.tabletop.domain.DrawingId;
import io.github.aldepe.taverna.tabletop.domain.DrawingKind;
import io.github.aldepe.taverna.tabletop.domain.Ink;
import io.github.aldepe.taverna.tabletop.domain.Point;
import io.github.aldepe.taverna.tabletop.domain.Thickness;
import io.github.aldepe.taverna.tabletop.domain.Witnesses;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.DoubleStream;
import java.util.stream.IntStream;

/** It is never updated: a drawing is there or it is not. */
@Entity
@Table(name = "drawing")
class DrawingEntity {

    @Id
    private UUID id;

    @Column(name = "map_id", nullable = false, updatable = false)
    private UUID mapId;

    @Column(name = "author_id", updatable = false)
    private UUID authorId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, updatable = false)
    private DrawingKind kind;

    /** An x, its y, the next x... */
    @Column(nullable = false, updatable = false)
    private double[] points;

    @Column(nullable = false, updatable = false)
    private String words;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, updatable = false)
    private Colour colour;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, updatable = false)
    private Thickness thickness;

    @Column(nullable = false, updatable = false)
    private boolean filled;

    @Column(nullable = false, updatable = false)
    private boolean hidden;

    @Column(name = "by_player", nullable = false, updatable = false)
    private boolean byPlayer;

    @Column(name = "drawn_at", nullable = false, updatable = false)
    private Instant drawnAt;

    /** For Hibernate. */
    protected DrawingEntity() {}

    DrawingEntity(Drawing drawing) {
        this.id = drawing.id().value();
        this.mapId = drawing.map().value();
        this.authorId = drawing.author().map(AccountId::value).orElse(null);
        this.kind = drawing.kind();
        this.points = drawing.points().stream()
                .flatMapToDouble(point -> DoubleStream.of(point.x(), point.y()))
                .toArray();
        this.words = drawing.words();
        this.colour = drawing.ink().colour();
        this.thickness = drawing.ink().thickness();
        this.filled = drawing.ink().filled();
        this.hidden = drawing.hidden();
        this.byPlayer = drawing.byPlayer();
        this.drawnAt = drawing.drawnAt();
    }

    UUID mapId() {
        return mapId;
    }

    List<Point> places() {
        return IntStream.range(0, points.length / 2)
                .mapToObj(i -> new Point(points[2 * i], points[2 * i + 1]))
                .toList();
    }

    Drawing toDrawing(Witnesses whoKnowsIt) {
        return new Drawing(
                new DrawingId(id),
                new MapId(mapId),
                Optional.ofNullable(authorId).map(AccountId::new),
                kind,
                places(),
                words,
                new Ink(colour, thickness, filled),
                hidden,
                byPlayer,
                whoKnowsIt,
                drawnAt);
    }
}
