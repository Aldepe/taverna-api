package io.github.aldepe.taverna.atlas;

import static io.github.aldepe.taverna.story.Stories.EVERYBODY;
import static io.github.aldepe.taverna.story.Stories.addPage;
import static io.github.aldepe.taverna.story.Stories.page;
import static io.github.aldepe.taverna.story.Stories.show;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import io.github.aldepe.taverna.Browser;
import io.github.aldepe.taverna.Campaigns;
import io.github.aldepe.taverna.Campaigns.Table;
import io.github.aldepe.taverna.IntegrationTest;
import io.github.aldepe.taverna.images.Pictures;
import io.github.aldepe.taverna.live.Device;
import io.github.aldepe.taverna.shared.Area;
import io.github.aldepe.taverna.shared.Mesh;
import java.io.ByteArrayOutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.HttpMethod;
import org.springframework.test.web.servlet.ResultActions;

/** A coast with a harbour, a lighthouse and a cave that nobody has heard about. */
@IntegrationTest
class LiveAtlasTest {

    private static final int WIDTH = 1200;
    private static final int HEIGHT = 600;
    private static final Mesh MESH = Mesh.over(WIDTH, HEIGHT);

    @Autowired
    Campaigns campaigns;

    @LocalServerPort
    int port;

    private Table table;
    private Browser dm;
    private Browser player;
    private Device listening;
    private String map;
    private UUID harbour;
    private UUID lighthouse;
    private UUID cave;

    @BeforeEach
    void aCoast() throws Exception {
        table = campaigns.withAPlayer();
        dm = table.dm();
        player = table.player();
        harbour = addPage(dm, table.id(), "PLACE", "Cabo Hondo");
        lighthouse = addPage(dm, table.id(), "PLACE", "El faro");
        cave = addPage(dm, table.id(), "PLACE", "La cueva de la marea");
        show(dm, table.id(), harbour, EVERYBODY);
        show(dm, table.id(), lighthouse, EVERYBODY);
        map = upload(dm, "Costa de Sal", null);
        put(harbour, 100, 100, "PORT");
        put(lighthouse, 500, 100, "LIGHTHOUSE");
        put(cave, 1000, 500, "CAVE");
        listening = Device.of(player, port).enter(table.id());
    }

    @AfterEach
    void goes() {
        listening.close();
    }

    @Test
    void thePlayersSeeTheMapWhenTheDmShowsItAndOnlyWhatTheyKnow() throws Exception {
        var road = UUID.randomUUID();
        var path = UUID.randomUUID();
        draw(road, harbour, lighthouse, List.of(300, 150)).andExpect(status().isNoContent());
        draw(path, lighthouse, cave, List.of()).andExpect(status().isNoContent());
        player.get(atlas()).andExpect(status().isOk()).andExpect(jsonPath("$", hasSize(0)));
        player.get("/api/v1/images/" + image()).andExpect(status().isNotFound());

        edit(true, 90.0, 0).andExpect(status().isNoContent());

        var news = listening.hears("WORLD_MAP");
        assertThat(news.at("/map/name").asString()).isEqualTo("Costa de Sal");
        assertThat(news.get("pins")).hasSize(2);
        assertThat(news.get("routes")).hasSize(1);
        player.get("/api/v1/images/" + image()).andExpect(status().isOk());
        player.get(atlas())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].map.kilometres").value(90.0))
                .andExpect(jsonPath("$[0].map.version").value(0))
                .andExpect(jsonPath("$[0].pins[*].place")
                        .value(containsInAnyOrder(harbour.toString(), lighthouse.toString())))
                .andExpect(jsonPath("$[0].routes[*].id").value(contains(road.toString())))
                .andExpect(jsonPath("$[0].routes[0].bends").value(contains(300.0, 150.0)))
                .andExpect(jsonPath("$[0].banner").doesNotExist());
        dm.get(atlas())
                .andExpect(jsonPath("$[0].map.version").value(1))
                .andExpect(jsonPath("$[0].pins", hasSize(3)))
                .andExpect(jsonPath("$[0].routes", hasSize(2)));

        // Now they hear about the cave. The story tells them, and the map has it when they ask again.
        show(dm, table.id(), cave, EVERYBODY);
        listening.hears("PAGE");
        player.get(atlas()).andExpect(jsonPath("$[0].pins", hasSize(3)));

        edit(false, null, 1).andExpect(status().isNoContent());
        assertThat(listening.hears("WORLD_MAP_GONE").get("id").asString()).isEqualTo(map);
        edit(true, null, 1)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.reason").value("WORLD_MAP_CHANGED"));
    }

    @Test
    void theGroupTravelsAndGetsToKnowTheLands() throws Exception {
        var road = UUID.randomUUID();
        draw(road, harbour, lighthouse, List.of(300, 150));
        dm.put(atlas(map) + "/lands", Map.of("reach", 80))
                .andExpect(jsonPath("$.reason").value("WORLD_MAP_NOT_IN_PIECES"));
        cut(dm).andExpect(status().isNoContent());
        travel(Map.of("place", harbour)).andExpect(status().isNoContent());
        dm.put(atlas(map) + "/lands", Map.of("reach", 80)).andExpect(status().isNoContent());
        edit(true, null, 0);

        // Nothing but the harbour, where they are.
        var first = listening.hears("WORLD_MAP");
        assertThat(first.get("pins")).hasSize(1);
        assertThat(first.at("/map/lands/reach").isMissingNode()).isTrue();
        assertThat(first.at("/banner/place").asString()).isEqualTo(harbour.toString());
        player.get("/api/v1/images/" + image()).andExpect(status().isNotFound());
        player.get("/api/v1/images/" + image() + "/small").andExpect(status().isNotFound());
        player.get(atlas(map) + "/pieces/0/0").andExpect(status().isOk());
        player.get(atlas(map) + "/pieces/1/0")
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.reason").value("LAND_NOT_KNOWN"));

        travel(Map.of("place", lighthouse, "by", List.of(road))).andExpect(status().isNoContent());

        var trip = listening.hears("WORLD_MAP");
        assertThat(trip.get("way").toString()).isEqualTo("[100.0,100.0,300.0,150.0,500.0,100.0]");
        assertThat(trip.get("pins")).hasSize(1);
        assertThat(trip.get("routes")).hasSize(1);
        assertThat(trip.at("/banner/place").asString()).isEqualTo(lighthouse.toString());
        player.get(atlas(map) + "/pieces/1/0").andExpect(status().isOk());
        travel(Map.of("place", harbour, "by", List.of(UUID.randomUUID())))
                .andExpect(jsonPath("$.reason").value("WAY_NOT_VALID"));

        // Somewhere without a name, and then nowhere.
        travel(Map.of("x", 1100, "y", 9999)).andExpect(status().isNoContent());
        var away = listening.hears("WORLD_MAP");
        assertThat(away.at("/banner/x").asDouble()).isEqualTo(1100);
        assertThat(away.at("/banner/y").asDouble()).as("nobody leaves the map").isEqualTo(HEIGHT);
        dm.delete(atlas() + "/banner").andExpect(status().isNoContent());
        assertThat(listening.hears("WORLD_MAP").get("bannerGone").asBoolean()).isTrue();
        travel(Map.of()).andExpect(jsonPath("$.reason").value("SPOT_NOT_VALID"));
    }

    @Test
    void theDmUncoversLandsByHand() throws Exception {
        dm.post(atlas(map) + "/lands", explore(Area.all(MESH), true))
                .andExpect(jsonPath("$.reason").value("NOTHING_COVERS_IT"));
        cut(dm);
        dm.put(atlas(map) + "/lands", Map.of("reach", 0)).andExpect(status().isNoContent());
        edit(true, null, 0);
        assertThat(listening.hears("WORLD_MAP").get("pins")).isEmpty();

        dm.post(atlas(map) + "/lands", explore(Area.all(MESH), true)).andExpect(status().isNoContent());
        var news = listening.hears("WORLD_MAP");
        assertThat(news.get("pins")).hasSize(2);
        assertThat(news.at("/map/lands/known").asString())
                .isEqualTo(Area.all(MESH).toText());

        dm.post(atlas(map) + "/lands", explore(Area.all(MESH), false)).andExpect(status().isNoContent());
        assertThat(listening.hears("WORLD_MAP").get("pinsGone")).hasSize(2);
        dm.post(atlas(map) + "/lands", explore(Area.all(Mesh.over(100, 100)), true))
                .andExpect(jsonPath("$.reason").value("LANDS_NOT_VALID"));

        dm.delete(atlas(map) + "/lands").andExpect(status().isNoContent());
        assertThat(listening.hears("WORLD_MAP").at("/map/lands").isMissingNode())
                .isTrue();
        player.get("/api/v1/images/" + image()).andExpect(status().isOk());
        assertThat(listening.everything()).doesNotContain(cave.toString()).doesNotContain("reach");
    }

    @Test
    void onlyTheDmTouchesTheMaps() throws Exception {
        var stranger = campaigns.withAPlayer();
        edit(true, null, 0);
        for (var who : List.of(player, stranger.dm())) {
            var denied = who == player ? status().isForbidden() : status().isNotFound();
            who.put(atlas(map) + "/pins/" + harbour, pin(1, 1, "CITY")).andExpect(denied);
            who.delete(atlas(map) + "/pins/" + harbour).andExpect(denied);
            who.put(atlas(map) + "/routes/" + UUID.randomUUID(), route(harbour, lighthouse, List.of()))
                    .andExpect(denied);
            who.delete(atlas(map) + "/routes/" + UUID.randomUUID()).andExpect(denied);
            who.put(atlas(map) + "/banner", Map.of("place", harbour)).andExpect(denied);
            who.delete(atlas() + "/banner").andExpect(denied);
            who.put(atlas(map) + "/lands", Map.of("reach", 0)).andExpect(denied);
            who.post(atlas(map) + "/lands", explore(Area.all(MESH), true)).andExpect(denied);
            who.delete(atlas(map) + "/lands").andExpect(denied);
            cut(who).andExpect(denied);
            who.put(atlas(map), Map.of("name", "Mía", "shown", true, "version", 1))
                    .andExpect(denied);
            who.delete(atlas(map)).andExpect(denied);
        }
        stranger.dm().get(atlas()).andExpect(status().isNotFound());
        stranger.dm().get(atlas(map) + "/pieces/0/0").andExpect(status().isNotFound());

        // Somebody who is the DM of another campaign cannot get there from it.
        var other = "/api/v1/campaigns/" + stranger.id() + "/atlas/" + map;
        stranger.dm().delete(other).andExpect(jsonPath("$.reason").value("WORLD_MAP_NOT_FOUND"));
        stranger.dm()
                .put(other + "/pins/" + harbour, pin(1, 1, "CITY"))
                .andExpect(jsonPath("$.reason").value("WORLD_MAP_NOT_FOUND"));
        var theirs = addPage(stranger.dm(), stranger.id(), "PLACE", "Otra costa");
        dm.put(atlas(map) + "/pins/" + theirs, pin(1, 1, "CITY"))
                .andExpect(jsonPath("$.reason").value("PAGE_NOT_FOUND"));
        var elvira = addPage(dm, table.id(), "PERSON", "Elvira");
        dm.put(atlas(map) + "/pins/" + elvira, pin(1, 1, "CITY"))
                .andExpect(jsonPath("$.reason").value("PAGE_NOT_FOUND"));
    }

    @Test
    void whatIsDeletedLeavesNothingBehind() throws Exception {
        var road = UUID.randomUUID();
        draw(road, harbour, lighthouse, List.of());
        travel(Map.of("place", lighthouse));
        var inside = upload(dm, "El faro por dentro", lighthouse);
        cut(dm);

        dm.delete(page(table.id(), lighthouse)).andExpect(status().isNoContent());

        dm.get(atlas())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].pins", hasSize(2)))
                .andExpect(jsonPath("$[0].routes", hasSize(0)))
                .andExpect(jsonPath("$[0].banner.x").value(500.0))
                .andExpect(jsonPath("$[0].banner.place").doesNotExist())
                .andExpect(jsonPath("$[1].map.id").value(inside))
                .andExpect(jsonPath("$[1].map.place").doesNotExist());
        dm.delete(atlas(map) + "/pins/" + harbour).andExpect(status().isNoContent());
        dm.get(atlas()).andExpect(jsonPath("$[0].pins", hasSize(1)));
        var file = image();
        try (var files = Files.list(Path.of("target/test-images", table.id()))) {
            assertThat(files.filter(it -> it.getFileName().toString().startsWith(file)))
                    .hasSizeGreaterThan(2);
        }
        dm.delete(atlas(map)).andExpect(status().isNoContent());
        dm.delete("/api/v1/trash/" + map).andExpect(status().isNoContent());
        try (var files = Files.list(Path.of("target/test-images", table.id()))) {
            assertThat(files.filter(it -> it.getFileName().toString().startsWith(file)))
                    .isEmpty();
        }
        dm.get(atlas()).andExpect(jsonPath("$", hasSize(1)));
    }

    // What each one asks for

    private String atlas() {
        return "/api/v1/campaigns/" + table.id() + "/atlas";
    }

    private String atlas(String id) {
        return atlas() + "/" + id;
    }

    private String upload(Browser who, String name, UUID place) throws Exception {
        var about = new HashMap<String, Object>(Map.of("name", name));
        about.put("place", place);
        return JsonPath.read(
                who.upload(
                                atlas(),
                                Map.of("image", Pictures.png(WIDTH, HEIGHT), "small", Pictures.png(60, 30)),
                                Map.of("map", about))
                        .andExpect(status().isCreated())
                        .andReturn()
                        .getResponse()
                        .getContentAsString(),
                "$.id");
    }

    private String image() throws Exception {
        return JsonPath.read(dm.get(atlas()).andReturn().getResponse().getContentAsString(), "$[0].map.image");
    }

    private static Map<String, Object> pin(double x, double y, String mark) {
        return Map.of("x", x, "y", y, "mark", mark, "size", 1, "turn", 0);
    }

    private void put(UUID place, double x, double y, String mark) throws Exception {
        dm.put(atlas(map) + "/pins/" + place, pin(x, y, mark)).andExpect(status().isNoContent());
    }

    private static Map<String, Object> route(UUID from, UUID to, List<Integer> bends) {
        return Map.of("from", from, "to", to, "bends", bends, "surface", "LAND");
    }

    private ResultActions draw(UUID id, UUID from, UUID to, List<Integer> bends) throws Exception {
        return dm.put(atlas(map) + "/routes/" + id, route(from, to, bends));
    }

    private ResultActions edit(boolean shown, Double kilometres, int version) throws Exception {
        var body = new HashMap<String, Object>(Map.of("name", "Costa de Sal", "shown", shown, "version", version));
        body.put("kilometres", kilometres);
        return dm.put(atlas(map), body);
    }

    private ResultActions travel(Map<String, Object> where) throws Exception {
        return dm.put(atlas(map) + "/banner", where);
    }

    private static Map<String, Object> explore(Area area, boolean known) {
        return Map.of("area", area.toText(), "known", known);
    }

    private ResultActions cut(Browser who) throws Exception {
        var all = new ByteArrayOutputStream();
        var sizes = new StringBuilder();
        for (var row = 0; row < MESH.pieceRows(); row++) {
            for (var column = 0; column < MESH.pieceColumns(); column++) {
                var piece = Pictures.jpeg(
                        Math.min(Mesh.PIECE, WIDTH - column * Mesh.PIECE),
                        Math.min(Mesh.PIECE, HEIGHT - row * Mesh.PIECE));
                all.writeBytes(piece);
                sizes.append(sizes.isEmpty() ? "" : ",").append(piece.length);
            }
        }
        return who.upload(
                HttpMethod.PUT,
                atlas(map) + "/pieces",
                Map.of("pieces", all.toByteArray()),
                Map.of("sizes", sizes.toString()));
    }
}
