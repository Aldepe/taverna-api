package io.github.aldepe.taverna.tabletop.infrastructure.persistence;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

interface TokenJpaRepository extends JpaRepository<TokenEntity, UUID> {

    /** With its states, because this is what every change begins with, and all the others wait in the meantime. */
    @Override
    @EntityGraph(attributePaths = {"creature", "creature.states"})
    Optional<TokenEntity> findById(UUID id);

    /** Always in the same order, so that two tokens on the same square do not take turns on top. */
    @Query("select t from TokenEntity t join fetch t.creature where t.mapId = :map order by t.id")
    List<TokenEntity> findOn(UUID map);

    @Query("select t from TokenEntity t join fetch t.creature where t.id in :ids")
    List<TokenEntity> findThese(List<UUID> ids);

    @Query("select t from TokenEntity t join fetch t.creature c where c.id = :creature order by t.id")
    List<TokenEntity> findOf(UUID creature);

    @Query("""
            select t from TokenEntity t join fetch t.creature c
            where c.imageId = :image and exists (select 1 from GameTableEntity g where g.mapId = t.mapId)""")
    List<TokenEntity> findOnTableWith(UUID image);

    int countByMapId(UUID mapId);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("delete from TokenEntity t where t.id = :id")
    void deleteDirectly(UUID id);
}
