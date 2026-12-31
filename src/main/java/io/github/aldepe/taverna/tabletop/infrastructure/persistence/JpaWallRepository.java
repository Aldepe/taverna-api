package io.github.aldepe.taverna.tabletop.infrastructure.persistence;

import io.github.aldepe.taverna.shared.MapId;
import io.github.aldepe.taverna.tabletop.application.WallRepositoryPort;
import io.github.aldepe.taverna.tabletop.domain.Wall;
import jakarta.persistence.EntityManager;
import java.util.List;
import org.springframework.stereotype.Repository;

@Repository
class JpaWallRepository implements WallRepositoryPort {

    private final WallJpaRepository walls;
    private final EntityManager entities;

    JpaWallRepository(WallJpaRepository walls, EntityManager entities) {
        this.walls = walls;
        this.entities = entities;
    }

    @Override
    public List<Wall> on(MapId map) {
        return walls.findByMapId(map.value()).stream().map(WallEntity::toWall).toList();
    }

    @Override
    public void add(List<Wall> some) {
        some.forEach(wall -> entities.persist(new WallEntity(wall)));
    }

    @Override
    public void save(Wall wall) {
        walls.findById(wall.id().value()).orElseThrow().open(wall.open());
    }

    @Override
    public void delete(List<Wall> some) {
        walls.deleteDirectly(some.stream().map(wall -> wall.id().value()).toList());
    }
}
