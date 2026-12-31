package io.github.aldepe.taverna.tabletop.application;

import io.github.aldepe.taverna.shared.MapId;
import io.github.aldepe.taverna.tabletop.domain.Wall;
import java.util.List;

public interface WallRepositoryPort {

    List<Wall> on(MapId map);

    void add(List<Wall> walls);

    void save(Wall wall);

    void delete(List<Wall> walls);
}
