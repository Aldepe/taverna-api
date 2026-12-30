package io.github.aldepe.taverna.tabletop.infrastructure.persistence;

import jakarta.persistence.LockModeType;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

interface GameTableJpaRepository extends JpaRepository<GameTableEntity, UUID> {

    @Modifying
    @Query(
            value = "insert into game_table (campaign_id, players_draw, stamp) values (:campaign, :playersDraw, :stamp)"
                    + " on conflict do nothing",
            nativeQuery = true)
    void addIfMissing(UUID campaign, boolean playersDraw, long stamp);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select t from GameTableEntity t where t.campaignId = :campaign")
    Optional<GameTableEntity> findAndLock(UUID campaign);

    /** The same rules as in the domain, asked to the database all at once. */
    @Query("""
            select count(t) > 0 from GameTableEntity t
            where exists (select 1 from BattleMapEntity m where m.id = t.mapId and m.imageId = :image)
               or exists (select 1 from TokenEntity k where k.mapId = t.mapId and k.creature.imageId = :image
                          and (k.hidden = false or k.creature.ownerId = :player))
               or exists (select 1 from CreatureEntity c where c.imageId = :image
                          and (c.ownerId is not null or c.bond <> NONE))""")
    boolean shows(UUID image, UUID player);
}
