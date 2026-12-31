package io.github.aldepe.taverna.tabletop;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.aldepe.taverna.IntegrationTest;
import io.github.aldepe.taverna.OldDatabase;
import java.util.UUID;
import javax.sql.DataSource;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

/** The fog does not cover what the players draw, and it has to know which of the drawings of before are theirs. */
@IntegrationTest
class FogMigrationTest {

    @Autowired
    DataSource database;

    @Test
    void theDrawingsOfThePlayersAreStillTheirs() {
        var old = new OldDatabase("before_the_fog", database, "12");
        var campaign = UUID.randomUUID();
        var image = UUID.randomUUID();
        var map = UUID.randomUUID();
        var dm = member(old, campaign, "Nerea", "DM");
        var player = member(old, campaign, "Jon", "PLAYER");
        old.insert(
                "image",
                "id, campaign_id, kind, name, format, width, height, bytes, uploaded_at",
                "'%s', '%s', 'MAP', 'La cueva', 'WEBP', 10, 10, 10, now()".formatted(image, campaign));
        old.insert(
                "battle_map",
                "id, campaign_id, name, image_id, width, height, grid_kind, grid_size, grid_x, grid_y, grid_visible,"
                        + " grid_metres, created_at, version",
                "'%s', '%s', 'La cueva', '%s', 10, 10, 'SQUARE', 10, 0, 0, true, 1.5, now(), 0"
                        .formatted(map, campaign, image));
        draw(old, map, "'" + dm + "'", "The one of the DM");
        draw(old, map, "'" + player + "'", "The one of a player");
        draw(old, map, "null", "The one of somebody who is not there any more");

        old.update();

        assertThat(old.readAll("select words from old.drawing where by_player", String.class))
                .containsExactly("The one of a player");
        assertThat(old.read("select cut from old.image", Boolean.class)).isFalse();
    }

    private static UUID member(OldDatabase old, UUID campaign, String name, String role) {
        var account = UUID.randomUUID();
        old.insert(
                "account",
                "id, email, name, password_hash, created_at",
                "'%s', '%s@example.com', '%s', 'x', now()".formatted(account, name.toLowerCase(), name));
        if (role.equals("DM")) {
            old.insert(
                    "campaign",
                    "id, name, description, created_at, version",
                    "'%s', 'La costa', '', now(), 0".formatted(campaign));
        }
        old.insert(
                "campaign_member",
                "campaign_id, account_id, role, joined_at",
                "'%s', '%s', '%s', now()".formatted(campaign, account, role));
        return account;
    }

    private static void draw(OldDatabase old, UUID map, String author, String words) {
        old.insert(
                "drawing",
                "id, map_id, author_id, kind, points, words, colour, thickness, filled, hidden, drawn_at",
                "'%s', '%s', %s, 'TEXT', '{1,1}', '%s', 'INK', 'THIN', false, false, now()"
                        .formatted(UUID.randomUUID(), map, author, words));
    }
}
