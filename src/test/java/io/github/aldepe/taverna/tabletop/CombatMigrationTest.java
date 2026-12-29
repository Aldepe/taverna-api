package io.github.aldepe.taverna.tabletop;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.aldepe.taverna.IntegrationTest;
import java.util.UUID;
import javax.sql.DataSource;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;

/** Somebody who was already playing with the version before this one finds everything where it was. */
@IntegrationTest
class CombatMigrationTest {

    private static final String SCHEMA = "before_the_combat";

    @Autowired
    DataSource database;

    @Autowired
    JdbcClient jdbc;

    @Test
    void theTokensOfBeforeGetTheirCreature() {
        migrateTo("5");
        var campaign = UUID.randomUUID();
        var player = UUID.randomUUID();
        var map = UUID.randomUUID();
        var image = UUID.randomUUID();
        var token = UUID.randomUUID();
        insert(
                "account",
                "id, email, name, password_hash, created_at",
                "'%s', 'jon@example.com', 'Jon', 'x', now()".formatted(player));
        insert(
                "campaign",
                "id, name, description, created_at, version",
                "'%s', 'La costa', '', now(), 0".formatted(campaign));
        insert(
                "image",
                "id, campaign_id, kind, name, format, width, height, bytes, uploaded_at",
                "'%s', '%s', 'MAP', 'La costa', 'WEBP', 10, 10, 10, now()".formatted(image, campaign));
        insert(
                "battle_map",
                "id, campaign_id, name, image_id, width, height, grid_kind, grid_size, grid_x, grid_y, grid_visible,"
                        + " grid_feet, created_at, version",
                "'%s', '%s', 'La costa', '%s', 10, 10, 'SQUARE', 10, 0, 0, true, 5, now(), 0"
                        .formatted(map, campaign, image));
        insert(
                "token",
                "id, map_id, name, image_id, x, y, size, rotation, owner_id, hidden, version",
                "'%s', '%s', 'Sir Aldric', '%s', 3, 4, 2, 90, '%s', true, 7".formatted(token, map, image, player));
        insert(
                "game_table",
                "campaign_id, map_id, players_draw, stamp",
                "'%s', '%s', false, 12".formatted(campaign, map));

        migrateTo("latest");

        assertThat(jdbc.sql(
                                ("select c.name || ' ' || c.size || ' ' || (c.owner_id = '%s') || ' ' || (c.image_id = '%s')"
                                                + " || ' ' || (c.campaign_id = '%s') || ' ' || (c.max_health is null)"
                                                + " || ' ' || t.x || ' ' || t.rotation || ' ' || t.hidden || ' ' || t.version"
                                                + " from %s.token t join %s.creature c on c.id = t.creature_id")
                                        .formatted(player, image, campaign, SCHEMA, SCHEMA))
                        .query(String.class)
                        .single())
                .isEqualTo("Sir Aldric 2 true true true true 3 90 true 7");
        assertThat(jdbc.sql("select grid_metres from " + SCHEMA + ".battle_map")
                        .query(Double.class)
                        .single())
                .isEqualTo(1.5);
        assertThat(jdbc.sql("select enemies_health || ' ' || companions_health || ' ' || stamp from " + SCHEMA
                                + ".game_table")
                        .query(String.class)
                        .single())
                .isEqualTo("WORD WORD 12");
    }

    private void migrateTo(String version) {
        Flyway.configure()
                .dataSource(database)
                .schemas(SCHEMA)
                .target(version)
                .load()
                .migrate();
    }

    private void insert(String table, String columns, String values) {
        jdbc.sql("insert into %s.%s (%s) values (%s)".formatted(SCHEMA, table, columns, values))
                .update();
    }
}
