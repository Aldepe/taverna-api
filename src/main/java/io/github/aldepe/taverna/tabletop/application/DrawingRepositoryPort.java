package io.github.aldepe.taverna.tabletop.application;

import io.github.aldepe.taverna.tabletop.domain.Drawing;
import io.github.aldepe.taverna.tabletop.domain.DrawingId;
import io.github.aldepe.taverna.tabletop.domain.MapId;
import java.util.List;
import java.util.Optional;

public interface DrawingRepositoryPort {

    Optional<Drawing> find(DrawingId id);

    /** In the order they were drawn, because the last one covers the others. */
    List<Drawing> on(MapId map);

    int count(MapId map);

    void add(Drawing drawing);

    void delete(List<Drawing> drawings);
}
