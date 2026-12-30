package io.github.aldepe.taverna.tabletop;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.aldepe.taverna.IntegrationTest;
import io.github.aldepe.taverna.OldDatabase;
import java.util.UUID;
import javax.sql.DataSource;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

/** Somebody who was already playing with the version before this one finds everything where it was. */
@IntegrationTest
class CombatMigrationTest {

    @Autowired
    DataSource database;

    @Test
    void theTokensOfBeforeGetTheirCreature() {
        var old = new OldDatabase("before_the_combat", database, "5");
        var campaign = UUID.randomUUID();
        var player = UUID.randomUUID();
        var map = UUID.randomUUID();
        var image = UUID.randomUUID();
        var token = UUID.randomUUID();
        old.insert(
                "account",
                "id, email, name, password_hash, created_at",
                "'%s', 'jon@example.com', 'Jon', 'x', now()".formatted(player));
        old.insert(
                "campaign",
                "id, name, description, created_at, version",
                "'%s', 'La costa', '', now(), 0".formatted(campaign));
        old.insert(
                "image",
                "id, campaign_id, kind, name, format, width, height, bytes, uploaded_at",
                "'%s', '%s', 'MAP', 'La costa', 'WEBP', 10, 10, 10, now()".formatted(image, campaign));
        old.insert(
                "battle_map",
                "id, campaign_id, name, image_id, width, height, grid_kind, grid_size, grid_x, grid_y, grid_visible,"
                        + " grid_feet, created_at, version",
                "'%s', '%s', 'La costa', '%s', 10, 10, 'SQUARE', 10, 0, 0, true, 5, now(), 0"
                        .formatted(map, campaign, image));
        old.insert(
                "token",
                "id, map_id, name, image_id, x, y, size, rotation, owner_id, hidden, version",
                "'%s', '%s', 'Sir Aldric', '%s', 3, 4, 2, 90, '%s', true, 7".formatted(token, map, image, player));
        old.insert(
                "game_table",
                "campaign_id, map_id, players_draw, stamp",
                "'%s', '%s', false, 12".formatted(campaign, map));

        old.update();

        assertThat(old.read(
                        ("select c.name || ' ' || c.size || ' ' || (c.owner_id = '%s') || ' ' || (c.image_id = '%s')"
                                        + " || ' ' || (c.campaign_id = '%s') || ' ' || (c.max_health is null)"
                                        + " || ' ' || t.x || ' ' || t.rotation || ' ' || t.hidden || ' ' || t.version"
                                        + " from old.token t join old.creature c on c.id = t.creature_id")
                                .formatted(player, image, campaign),
                        String.class))
                .isEqualTo("Sir Aldric 2 true true true true 3 90 true 7");
        assertThat(old.read("select grid_metres from old.battle_map", Double.class))
                .isEqualTo(1.5);
        assertThat(old.read(
                        "select enemies_health || ' ' || companions_health || ' ' || stamp from old.game_table",
                        String.class))
                .isEqualTo("WORD WORD 12");
    }
}
