package io.github.aldepe.taverna.heroes.infrastructure.persistence;

import io.github.aldepe.taverna.heroes.application.HeroRepositoryPort;
import io.github.aldepe.taverna.heroes.domain.Companion;
import io.github.aldepe.taverna.heroes.domain.Hero;
import io.github.aldepe.taverna.heroes.infrastructure.view.BuildView;
import io.github.aldepe.taverna.heroes.infrastructure.view.PlayView;
import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.shared.CreatureId;
import io.github.aldepe.taverna.shared.EntryId;
import jakarta.persistence.EntityManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import tools.jackson.databind.json.JsonMapper;

/**
 * What a player has chosen is a document: nobody ever looks for a part of it, and everything that is asked about a
 * character comes out of all of it.
 */
@Repository
class PostgresHeroes implements HeroRepositoryPort {

    private static final int FIRST_LEVEL = 1;

    private final JdbcClient database;
    private final JsonMapper mapper;
    private final EntityManager entities;

    PostgresHeroes(JdbcClient database, JsonMapper mapper, EntityManager entities) {
        this.database = database;
        this.mapper = mapper;
        this.entities = entities;
    }

    @Override
    public Optional<Hero> find(CampaignId campaign, CreatureId id) {
        return database.sql("select * from hero where campaign_id = :campaign and creature_id = :id")
                .param("campaign", campaign.value())
                .param("id", id.value())
                .query((row, number) -> toHero(row))
                .optional();
    }

    @Override
    public List<Hero> in(CampaignId campaign) {
        return database.sql("select * from hero where campaign_id = :campaign order by created_at, creature_id")
                .param("campaign", campaign.value())
                .query((row, number) -> toHero(row))
                .list();
    }

    @Override
    public void save(Hero hero) {
        // The figure of a new one can still be waiting to be written.
        entities.flush();
        database.sql("""
                        insert into hero (creature_id, campaign_id, build, play, granted_level, version, created_at)
                        values (:id, :campaign, cast(:build as jsonb), cast(:play as jsonb), :granted, :version, now())
                        on conflict (creature_id) do update set
                            build = excluded.build, play = excluded.play, granted_level = excluded.granted_level,
                            version = excluded.version
                        """)
                .param("id", hero.id().value())
                .param("campaign", hero.campaign().value())
                .param("build", mapper.writeValueAsString(BuildView.of(hero.build())))
                .param("play", mapper.writeValueAsString(PlayView.of(hero.play())))
                .param("granted", hero.granted())
                .param("version", hero.version())
                .update();
    }

    private Hero toHero(ResultSet row) throws SQLException {
        return new Hero(
                new CreatureId(row.getObject("creature_id", UUID.class)),
                new CampaignId(row.getObject("campaign_id", UUID.class)),
                mapper.readValue(row.getString("build"), BuildView.class).toBuild(),
                mapper.readValue(row.getString("play"), PlayView.class).toPlay(),
                row.getInt("granted_level"),
                row.getInt("version"));
    }

    @Override
    public int partyLevel(CampaignId campaign) {
        return database.sql("select level from party where campaign_id = :campaign")
                .param("campaign", campaign.value())
                .query(Integer.class)
                .optional()
                .orElse(FIRST_LEVEL);
    }

    @Override
    public void savePartyLevel(CampaignId campaign, int level) {
        database.sql("""
                        insert into party (campaign_id, level) values (:campaign, :level)
                        on conflict (campaign_id) do update set level = excluded.level
                        """)
                .param("campaign", campaign.value())
                .param("level", level)
                .update();
    }

    /** It is somewhere in the document, and there is nothing else like an identifier. */
    @Override
    public boolean areUsing(EntryId entry) {
        return database.sql("""
                        select exists (select 1 from hero where strpos(build::text, :entry) > 0)
                            or exists (select 1 from companion where entry_id = :id)
                        """)
                .param("entry", entry.toString())
                .param("id", entry.value())
                .query(Boolean.class)
                .single();
    }

    @Override
    public List<Companion> companionsIn(CampaignId campaign) {
        return database.sql("""
                        select c.* from companion c join hero h on h.creature_id = c.hero_id
                        where h.campaign_id = :campaign order by c.created_at, c.creature_id
                        """)
                .param("campaign", campaign.value())
                .query((row, number) -> new Companion(
                        new CreatureId(row.getObject("creature_id", UUID.class)),
                        new CreatureId(row.getObject("hero_id", UUID.class)),
                        new EntryId(row.getObject("entry_id", UUID.class))))
                .list();
    }

    @Override
    public void add(Companion companion) {
        entities.flush();
        database.sql("""
                        insert into companion (creature_id, hero_id, entry_id, created_at)
                        values (:id, :hero, :entry, now())
                        """)
                .param("id", companion.id().value())
                .param("hero", companion.hero().value())
                .param("entry", companion.entry().value())
                .update();
    }
}
