package io.github.aldepe.taverna.tabletop;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import io.github.aldepe.taverna.Campaigns;
import io.github.aldepe.taverna.Campaigns.Table;
import io.github.aldepe.taverna.IntegrationTest;
import io.github.aldepe.taverna.People;
import io.github.aldepe.taverna.images.Pictures;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpMethod;

/** Getting the maps ready, which is what happens before people play. */
@IntegrationTest
class MapApiTest {

    @Autowired
    People people;

    @Autowired
    Campaigns campaigns;

    @Value("${taverna.images-dir}")
    Path folder;

    private Table table;
    private String maps;
    private String coast;

    @BeforeEach
    void aCampaignWithAMap() throws Exception {
        table = campaigns.withAPlayer();
        maps = Maps.address(table.id());
        coast = Maps.add(table.dm(), table.id(), "La costa");
    }

    @Test
    void aMapIsReadyButNobodySeesItUntilItIsOnTheTable() throws Exception {
        table.dm().get(maps).andExpect(jsonPath("$[*].name", contains("La costa")));
        table.player()
                .get("/api/v1/campaigns/" + table.id() + "/table")
                .andExpect(jsonPath("$.map").doesNotExist());
        table.player()
                .get(maps + "/" + coast)
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.reason").value("MAP_NOT_FOUND"));

        Maps.show(table.dm(), table.id(), coast).andExpect(status().isNoContent());

        table.player()
                .get("/api/v1/campaigns/" + table.id() + "/table")
                .andExpect(jsonPath("$.map").value(coast))
                .andExpect(jsonPath("$.playersDraw").value(true))
                .andExpect(jsonPath("$.dm").value(false));
        table.player()
                .get(maps + "/" + coast)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("La costa"))
                // They are the ones of the image, whatever the request had said.
                .andExpect(jsonPath("$.width").value(40))
                .andExpect(jsonPath("$.height").value(24))
                .andExpect(jsonPath("$.grid.kind").value("SQUARE"))
                .andExpect(jsonPath("$.tokens", hasSize(0)));
    }

    @Test
    void thePlayersOnlyGetTheImageOfTheMapThatIsOnTheTable() throws Exception {
        String image =
                JsonPath.read(table.dm().get(maps).andReturn().getResponse().getContentAsString(), "$[0].image");
        var address = "/api/v1/images/" + image;

        table.dm().get(address + "/small").andExpect(content().bytes(Pictures.webp()));
        table.player().get(address).andExpect(status().isNotFound());
        table.player().get(address + "/small").andExpect(status().isNotFound());

        Maps.show(table.dm(), table.id(), coast);
        table.player().get(address).andExpect(status().isOk());
        people.signedIn("Oier").get(address).andExpect(status().isNotFound());

        Maps.show(table.dm(), table.id(), null).andExpect(status().isNoContent());
        table.player().get(address).andExpect(status().isNotFound());
    }

    @ParameterizedTest
    @CsvSource({
        "GET, /maps, 403",
        "GET, /maps/{map}, 404",
        "PUT, /maps/{map}, 403",
        "DELETE, /maps/{map}, 403",
        "PUT, /table/map, 403",
        "PUT, /table/drawing, 403"
    })
    void eachOneCanDoWhatTheirRoleAllows(String method, String path, int forPlayers) throws Exception {
        var address = "/api/v1/campaigns/" + table.id() + path.replace("{map}", coast);
        var body = Map.of("name", "Otro", "grid", Maps.GRID, "version", 0, "map", coast, "allowed", false);

        people.browser().send(HttpMethod.valueOf(method), address, body).andExpect(status().isUnauthorized());
        people.signedIn("Oier").send(HttpMethod.valueOf(method), address, body).andExpect(status().isNotFound());
        table.player().send(HttpMethod.valueOf(method), address, body).andExpect(status().is(forPlayers));

        table.dm().get(maps + "/" + coast).andExpect(jsonPath("$.name").value("La costa"));
    }

    @Test
    void onlyTheDmUploadsMaps() throws Exception {
        Maps.upload(table.player(), table.id(), "Otro").andExpect(status().isForbidden());
        Maps.upload(people.signedIn("Oier"), table.id(), "Otro").andExpect(status().isNotFound());

        table.dm().get(maps).andExpect(jsonPath("$", hasSize(1)));
    }

    @Test
    void aMapThatIsNotRightLeavesNothingBehind() throws Exception {
        var before = filesOf(table.id());
        var badGrid = new HashMap<>(Maps.GRID);
        badGrid.put("size", 0);
        table.dm()
                .upload(
                        maps,
                        Map.of("image", Pictures.webp(), "small", Pictures.webp()),
                        Map.of("map", Map.of("name", "Otro", "grid", badGrid)))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.reason").value("GRID_NOT_VALID"));
        // The big one is already saved when the small one turns out to be something else.
        table.dm()
                .upload(
                        maps,
                        Map.of("image", Pictures.webp(), "small", Pictures.png(10, 10)),
                        Map.of("map", Map.of("name", "Otro", "grid", Maps.GRID)))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.reason").value("NOT_AN_IMAGE"));

        table.dm().get(maps).andExpect(jsonPath("$", hasSize(1)));
        assertThat(filesOf(table.id())).isEqualTo(before);
    }

    @Test
    void aMapChangesItsNameAndItsGrid() throws Exception {
        var hexagons = Map.of("kind", "HEX_ROWS", "size", 12.5, "x", 3, "y", -2, "visible", false, "metres", 3);
        table.dm()
                .put(maps + "/" + coast, Map.of("name", "El faro", "grid", hexagons, "version", 0))
                .andExpect(status().isNoContent());

        table.dm()
                .get(maps + "/" + coast)
                .andExpect(jsonPath("$.name").value("El faro"))
                .andExpect(jsonPath("$.grid.kind").value("HEX_ROWS"))
                .andExpect(jsonPath("$.grid.size").value(12.5))
                .andExpect(jsonPath("$.grid.y").value(-2.0))
                .andExpect(jsonPath("$.version").value(1));
        table.dm()
                .put(maps + "/" + coast, Map.of("name", "La costa", "grid", hexagons, "version", 0))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.reason").value("MAP_CHANGED"));
    }

    @Test
    void aDeletedMapTakesItsImageWithIt() throws Exception {
        Maps.show(table.dm(), table.id(), coast);
        assertThat(filesOf(table.id())).isEqualTo(2);

        table.dm().delete(maps + "/" + coast).andExpect(status().isNoContent());
        assertThat(filesOf(table.id())).as("they stay while it can come back").isEqualTo(2);
        table.dm().delete("/api/v1/trash/" + coast).andExpect(status().isNoContent());

        assertThat(filesOf(table.id())).isZero();
        table.dm().get(maps).andExpect(jsonPath("$", hasSize(0)));
        table.player()
                .get("/api/v1/campaigns/" + table.id() + "/table")
                .andExpect(jsonPath("$.map").doesNotExist());
    }

    @Test
    void theMapsOfACampaignAreNotReachedFromAnother() throws Exception {
        var other = campaigns.create(table.dm(), "Mil y una deudas");

        table.dm().get(Maps.address(other) + "/" + coast).andExpect(status().isNotFound());
        Maps.show(table.dm(), other, coast).andExpect(status().isNotFound());
        Maps.show(table.dm(), other, UUID.randomUUID().toString()).andExpect(status().isNotFound());
    }

    private int filesOf(String campaign) {
        var files = folder.resolve(campaign).toFile().list();
        return files == null ? 0 : files.length;
    }
}
