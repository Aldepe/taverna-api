package io.github.aldepe.taverna.tabletop.infrastructure.persistence;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

interface WallJpaRepository extends JpaRepository<WallEntity, UUID> {

    List<WallEntity> findByMapId(UUID mapId);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("delete from WallEntity w where w.id in :ids")
    void deleteDirectly(List<UUID> ids);
}
