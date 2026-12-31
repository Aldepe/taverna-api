package io.github.aldepe.taverna.archive.infrastructure.rows;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import io.github.aldepe.taverna.Browser;
import io.github.aldepe.taverna.IntegrationTest;
import io.github.aldepe.taverna.People;
import io.github.aldepe.taverna.archive.WholeCampaigns;
import io.github.aldepe.taverna.archive.WholeCampaigns.Whole;
import io.github.aldepe.taverna.archive.application.OpenTrash;
import io.github.aldepe.taverna.archive.infrastructure.rows.RowStore.Rows;
import io.github.aldepe.taverna.live.Device;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;
import java.util.stream.Collectors;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.jdbc.core.simple.JdbcClient;
import tools.jackson.databind.json.JsonMapper;

/** What somebody deletes goes to the trash, and comes back as it was. Exactly: row by row. */
@IntegrationTest
class TrashTest {

    @Autowired
    WholeCampaigns campaigns;

    @Autowired
    People people;

    @Autowired
    OpenTrash openTrash;

    @Autowired
    JdbcClient database;

    @Autowired
    JsonMapper mapper;

    @Value("${taverna.images-dir}")
    Path images;

    @LocalServerPort
    int port;

    private Whole whole;

    @BeforeEach
    void aCampaign() throws Exception {
        whole = campaigns.create();
    }

    /** Every row of the campaign. */
    private Map<String, Set<String>> everything() {
        var store = new RowStore(database, mapper);
        var rows = new Rows();
        store.collect(rows, "campaign", List.of(whole.id()), Set.of("trash"));
        var all = new TreeMap<String, Set<String>>();
        rows.tables()
                .forEach(table -> all.put(
                        table, rows.of(table).stream().map(Object::toString).collect(Collectors.toSet())));
        return all;
    }

    private Set<String> files() throws IOException {
        var folder = images.resolve(whole.id());
        if (!Files.isDirectory(folder)) {
            return Set.of();
        }
        try (var all = Files.list(folder)) {
            return all.map(file -> file.getFileName().toString()).collect(Collectors.toSet());
        }
    }

    private String trash() {
        return whole.address() + "/trash";
    }

    private static void bringBack(Browser who, UUID thing) throws Exception {
        who.post("/api/v1/trash/" + thing + "/return", Map.of()).andExpect(status().isNoContent());
    }

    /**
     * What is happening now does not come back: a scene that was on the screen, or a map that was on the table. And what
     * counts the changes goes on counting.
     */
    private static final Map<String, Set<String>> CHANGED_BY_DELETING = Map.of(
            "MAP", Set.of("game_table"),
            "PAGE", Set.of("stage", "page"),
            "PIECE", Set.of(),
            "TIE", Set.of(),
            "NOTE", Set.of(),
            "WORLD_MAP", Set.of(),
            "IMAGE", Set.of(),
            "CHARACTER", Set.of("fighter", "combat_turn", "game_table", "fog"));

    @ParameterizedTest
    @CsvSource({
        "PAGE, scene, /pages/",
        "PAGE, place, /pages/",
        "PAGE, ambush, /pages/",
        "MAP, map, /maps/",
        "WORLD_MAP, world, /atlas/",
        "CHARACTER, hero, /characters/",
        "TIE, tie, /ties/",
        "IMAGE, token-image, /token-images/"
    })
    void whatComesBackIsAsItWas(String kind, String thing, String address) throws Exception {
        var before = everything();
        var filesBefore = files();
        var id = whole.the(thing);

        whole.dm().delete(whole.address() + address + id).andExpect(status().isNoContent());

        assertThat(everything()).isNotEqualTo(before);
        assertThat(files()).as("the files stay while it is in the trash").isEqualTo(filesBefore);
        whole.dm()
                .get(trash())
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].id").value(id.toString()))
                .andExpect(jsonPath("$[0].kind").value(kind))
                .andExpect(jsonPath("$[0].name").isNotEmpty())
                .andExpect(jsonPath("$[0].by").value("Nerea"));

        bringBack(whole.dm(), id);

        var after = everything();
        for (var table : before.keySet()) {
            if (!CHANGED_BY_DELETING.get(kind).contains(table)) {
                assertThat(after.get(table)).as(table).isEqualTo(before.get(table));
            }
        }
        assertThat(after.keySet()).isEqualTo(before.keySet());
        whole.dm().get(trash()).andExpect(jsonPath("$", empty()));
    }

    @Test
    void aWholeCampaignComesBackToo() throws Exception {
        var before = everything();
        var filesBefore = files();
        whole.dm().delete(whole.address()).andExpect(status().isNoContent());
        whole.player().get(whole.address()).andExpect(status().isNotFound());
        assertThat(everything()).isEmpty();

        whole.player().get("/api/v1/trash").andExpect(jsonPath("$", empty()));
        whole.player().post("/api/v1/trash/" + whole.id() + "/return", Map.of()).andExpect(status().isNotFound());
        whole.dm()
                .get("/api/v1/trash")
                .andExpect(jsonPath("$[*].kind", contains("CAMPAIGN")))
                .andExpect(jsonPath("$[0].name").value("La sombra del faro"));
        bringBack(whole.dm(), UUID.fromString(whole.id()));

        assertThat(everything()).isEqualTo(before);
        assertThat(files()).isEqualTo(filesBefore);
        whole.player().get(whole.address()).andExpect(status().isOk());
        whole.player().get(whole.address() + "/heroes/" + whole.the("hero")).andExpect(status().isOk());
    }

    @Test
    void whatWasInsideOfAPageGoesBackIn() throws Exception {
        whole.dm().delete(whole.address() + "/pages/" + whole.the("place")).andExpect(status().isNoContent());
        assertThat(parentOfTheCave()).isNull();

        bringBack(whole.dm(), whole.the("place"));

        assertThat(parentOfTheCave()).isEqualTo(whole.the("place"));
    }

    private UUID parentOfTheCave() {
        return database.sql("select parent_id from page where id = :id")
                .param("id", whole.the("cave"))
                .query((row, number) -> Optional.ofNullable(row.getObject(1, UUID.class)))
                .single()
                .orElse(null);
    }

    @Test
    void theMonstersThatWereOnlyOnAMapComeBackWithIt() throws Exception {
        whole.dm().delete(whole.address() + "/maps/" + whole.the("map")).andExpect(status().isNoContent());
        assertThat(count("creature", "id", whole.the("goblin"))).isZero();
        assertThat(count("creature", "id", whole.the("hero"))).isOne();

        bringBack(whole.dm(), whole.the("map"));

        whole.dm()
                .get(whole.address() + "/maps/" + whole.the("map"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tokens[*].id")
                        .value(containsInAnyOrder(
                                whole.the("goblin").toString(),
                                whole.the("hero").toString())));
    }

    private int count(String table, String column, UUID value) {
        return database.sql("select count(*) from %s where %s = :value".formatted(table, column))
                .param("value", value)
                .query(Integer.class)
                .single();
    }

    @Test
    void theTokensGetTheirImageAgain() throws Exception {
        database.sql("update creature set image_id = :image where id = :goblin")
                .param("image", whole.the("token-image"))
                .param("goblin", whole.the("goblin"))
                .update();
        whole.dm()
                .delete(whole.address() + "/token-images/" + whole.the("token-image"))
                .andExpect(status().isNoContent());
        assertThat(count("creature", "image_id", whole.the("token-image"))).isZero();

        bringBack(whole.dm(), whole.the("token-image"));

        assertThat(count("creature", "image_id", whole.the("token-image"))).isOne();
        whole.dm().get("/api/v1/images/" + whole.the("token-image")).andExpect(status().isOk());
    }

    /** And they are of the DM, not of the campaign, so they are in the trash of all of theirs. */
    @Test
    void whatTheDmHasWrittenComesBackWithItsFace() throws Exception {
        database.sql("delete from enemy").update();
        var monster = whole.address() + "/monsters/" + whole.the("monster");
        whole.dm().delete(monster).andExpect(status().isNoContent());
        whole.dm()
                .get(trash())
                .andExpect(jsonPath("$[*].kind", contains("ENTRY")))
                .andExpect(jsonPath("$[0].name").value("Trasgo tuerto"));
        whole.player().get(trash()).andExpect(jsonPath("$", empty()));

        bringBack(whole.dm(), whole.the("monster"));

        whole.dm()
                .get(whole.address() + "/catalogue/" + whole.the("monster"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Trasgo tuerto"));
        var face = database.sql("select face_id from entry where id = :id")
                .param("id", whole.the("monster"))
                .query(UUID.class)
                .single();
        whole.dm().get("/api/v1/images/" + face).andExpect(status().isOk());
    }

    @Test
    void eachPlayerOnlySeesWhatTheyHaveDeleted() throws Exception {
        whole.player().delete(whole.address() + "/notes/" + whole.the("note")).andExpect(status().isNoContent());
        whole.dm().delete(whole.address() + "/ties/" + whole.the("tie")).andExpect(status().isNoContent());

        whole.player()
                .get(trash())
                .andExpect(jsonPath("$[*].name", contains("El farero miente")))
                .andExpect(jsonPath("$[*].kind", contains("NOTE")));
        whole.dm().get(trash()).andExpect(jsonPath("$[*].kind", contains("TIE", "NOTE")));
        for (var intruder : new Browser[] {whole.player(), people.signedIn("Oier")}) {
            var address = "/api/v1/trash/" + whole.the("tie");
            intruder.post(address + "/return", Map.of())
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.reason").value("NOT_IN_THE_TRASH"));
            intruder.delete(address).andExpect(status().isNotFound());
        }
        people.signedIn("Oier").get(trash()).andExpect(status().isNotFound());
        people.browser().get(trash()).andExpect(status().isUnauthorized());

        bringBack(whole.player(), whole.the("note"));
        whole.player()
                .get(whole.address() + "/notes")
                .andExpect(jsonPath("$[*].id", contains(whole.the("note").toString())));
    }

    @Test
    void whatItWasInHasToComeBackFirst() throws Exception {
        var piece = whole.address() + "/pages/" + whole.the("scene") + "/pieces/" + whole.the("secret");
        whole.dm().delete(piece).andExpect(status().isNoContent());
        whole.dm().delete(whole.address() + "/pages/" + whole.the("scene")).andExpect(status().isNoContent());

        whole.dm()
                .post("/api/v1/trash/" + whole.the("secret") + "/return", Map.of())
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.reason").value("NOWHERE_TO_GO_BACK"));
        bringBack(whole.dm(), whole.the("scene"));
        bringBack(whole.dm(), whole.the("secret"));

        whole.dm()
                .get(whole.address() + "/pages/" + whole.the("scene"))
                .andExpect(jsonPath("$.page.pieces", hasSize(2)));
    }

    @Test
    void emptyingItIsForGood() throws Exception {
        whole.dm().delete(whole.address() + "/maps/" + whole.the("map")).andExpect(status().isNoContent());
        var filesBefore = files();

        whole.dm().delete("/api/v1/trash/" + whole.the("map")).andExpect(status().isNoContent());

        assertThat(files()).hasSizeLessThan(filesBefore.size());
        whole.dm().get(trash()).andExpect(jsonPath("$", empty()));
    }

    @Test
    void afterThirtyDaysItGoesAwayByItself() throws Exception {
        whole.dm().delete(whole.address() + "/ties/" + whole.the("tie")).andExpect(status().isNoContent());
        whole.dm().delete(whole.address()).andExpect(status().isNoContent());
        var another = campaigns.create();
        another.dm().delete(another.address()).andExpect(status().isNoContent());
        database.sql("update trash set deleted_at = now() - interval '31 days' where id = :id")
                .param("id", UUID.fromString(whole.id()))
                .update();

        openTrash.forgetTheOldOnes();

        whole.dm().get("/api/v1/trash").andExpect(jsonPath("$", empty()));
        assertThat(images.resolve(whole.id())).doesNotExist();
        another.dm().get("/api/v1/trash").andExpect(jsonPath("$", hasSize(1)));
        assertThat(images.resolve(another.id())).exists();
    }

    @Test
    void whoeverHasTheCampaignOpenIsToldToLookAgain() throws Exception {
        whole.dm().delete(whole.address() + "/ties/" + whole.the("tie")).andExpect(status().isNoContent());
        try (var player = Device.of(whole.player(), port).enter(whole.id())) {
            bringBack(whole.dm(), whole.the("tie"));

            player.hears("AGAIN");
        }
    }
}
