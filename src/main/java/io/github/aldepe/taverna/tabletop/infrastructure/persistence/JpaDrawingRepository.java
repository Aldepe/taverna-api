package io.github.aldepe.taverna.tabletop.infrastructure.persistence;

import io.github.aldepe.taverna.shared.MapId;
import io.github.aldepe.taverna.tabletop.application.DrawingRepositoryPort;
import io.github.aldepe.taverna.tabletop.domain.Drawing;
import io.github.aldepe.taverna.tabletop.domain.DrawingId;
import jakarta.persistence.EntityManager;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Repository;

@Repository
class JpaDrawingRepository implements DrawingRepositoryPort {

    private final DrawingJpaRepository drawings;
    private final UnderTheFog underTheFog;
    private final EntityManager entities;

    JpaDrawingRepository(DrawingJpaRepository drawings, UnderTheFog underTheFog, EntityManager entities) {
        this.drawings = drawings;
        this.underTheFog = underTheFog;
        this.entities = entities;
    }

    @Override
    public Optional<Drawing> find(DrawingId id) {
        return drawings.findById(id.value())
                .map(row -> underTheFog.drawings(List.of(row)).getFirst());
    }

    @Override
    public List<Drawing> on(MapId map) {
        return underTheFog.drawings(drawings.findByMapIdOrderByDrawnAtAscIdAsc(map.value()));
    }

    @Override
    public int count(MapId map) {
        return drawings.countByMapId(map.value());
    }

    @Override
    public void add(Drawing drawing) {
        entities.persist(new DrawingEntity(drawing));
    }

    @Override
    public void delete(List<Drawing> which) {
        drawings.deleteDirectly(
                which.stream().map(drawing -> drawing.id().value()).toList());
    }
}
