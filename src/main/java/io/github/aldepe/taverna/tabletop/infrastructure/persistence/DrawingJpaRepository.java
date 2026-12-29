package io.github.aldepe.taverna.tabletop.infrastructure.persistence;

import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

interface DrawingJpaRepository extends JpaRepository<DrawingEntity, UUID> {

    List<DrawingEntity> findByMapIdOrderByDrawnAtAscIdAsc(UUID mapId);

    int countByMapId(UUID mapId);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("delete from DrawingEntity d where d.id in :ids")
    void deleteDirectly(Collection<UUID> ids);
}
