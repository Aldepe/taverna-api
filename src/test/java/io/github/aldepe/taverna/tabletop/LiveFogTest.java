package io.github.aldepe.taverna.tabletop;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import io.github.aldepe.taverna.Browser;
import io.github.aldepe.taverna.Campaigns;
import io.github.aldepe.taverna.Campaigns.Table;
import io.github.aldepe.taverna.IntegrationTest;
import io.github.aldepe.taverna.live.Device;
import io.github.aldepe.taverna.shared.Area;
import io.github.aldepe.taverna.shared.Mesh;
import java.awt.Color;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.HttpMethod;
import org.springframework.test.web.servlet.ResultActions;
import tools.jackson.databind.JsonNode;

/** A map of three pieces by two, red on the left and blue on the right, and what each one gets of it. */
@IntegrationTest
class LiveFogTest {

    private static final int WIDTH = 1200;
    private static final int HEIGHT = 600;
    private static final Mesh MESH = Mesh.over(WIDTH, HEIGHT);
    private static final int MIDDLE = 600;
    private static final Color PARCHMENT = new Color(0xE6D7B5);

    @Autowired
    Campaigns campaigns;

    @LocalServerPort
    int port;

    private Table table;
    private String map;
    private String image;
    private Device dm;
    private Device player;

    @BeforeEach
    void aMapOnTheTable() throws Exception {
        table = campaigns.withAPlayer();
        var grid = Map.of("kind", "SQUARE", "size", 100, "x", 0, "y", 0, "visible", true, "metres", 1.5);
        map = JsonPath.read(
                table.dm()
                        .upload(
                                Maps.address(table.id()),
                                Map.of("image", paint(0, 0, WIDTH, HEIGHT, "png"), "small", paint(0, 0, 60, 30, "png")),
                                Map.of("map", Map.of("name", "La cueva", "grid", grid)))
                        .andExpect(status().isCreated())
                        .andReturn()
                        .getResponse()
                        .getContentAsString(),
                "$.id");
        Maps.show(table.dm(), table.id(), map).andExpect(status().isNoContent());
        image = JsonPath.read(
                table.dm().get(address()).andReturn().getResponse().getContentAsString(), "$.image");
        dm = Device.of(table.dm(), port).enter(table.id());
        player = Device.of(table.player(), port).enter(table.id());
    }

    @AfterEach
    void everybodyGoes() {
        dm.close();
        player.close();
    }

    @Test
    void thePlayersOnlyGetThePartsOfTheImageThatTheyHaveSeen() throws Exception {
        table.player().get("/api/v1/images/" + image).andExpect(status().isOk());
        cover(false, false)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.reason").value("NOT_IN_PIECES"));
        cut(table.dm(), pieces()).andExpect(status().isNoContent());
        cut(table.dm(), pieces()).andExpect(status().isNoContent());
        cover(false, false).andExpect(status().isNoContent());

        table.player().get("/api/v1/images/" + image).andExpect(status().isNotFound());
        table.player().get("/api/v1/images/" + image + "/small").andExpect(status().isNotFound());
        table.dm().get("/api/v1/images/" + image).andExpect(status().isOk());
        for (var column = 0; column < 3; column++) {
            piece(column, 0).andExpect(status().isNotFound());
        }

        var open = box(400, 100, 700, 300);
        assertDone(dm, Map.of("type", "UNCOVER", "area", open.toText()));

        var left = pictureOf(piece(0, 0));
        assertThat(left.getWidth()).isEqualTo(Mesh.PIECE);
        assertLike(left.getRGB(450, 200), Color.RED);
        assertLike(left.getRGB(300, 200), PARCHMENT);
        assertLike(left.getRGB(450, 400), PARCHMENT);
        var right = pictureOf(piece(1, 0));
        assertLike(right.getRGB(650 - Mesh.PIECE, 200), Color.BLUE);
        assertLike(right.getRGB(800 - Mesh.PIECE, 200), PARCHMENT);
        piece(2, 0).andExpect(status().isNotFound());
        piece(0, 1).andExpect(status().isNotFound());
        piece(7, 7).andExpect(status().isNotFound());
        piece(-1, 0).andExpect(status().isNotFound());

        // While what is seen of it is the same, the browser can keep it.
        table.player()
                .get(address() + "/pieces/0/0?seen=" + open.printOf(0, 0))
                .andExpect(header().string("Cache-Control", containsString("immutable")));
        table.player().get(address() + "/pieces/0/0?seen=1234").andExpect(header().string("Cache-Control", "no-store"));

        assertDone(dm, Map.of("type", "UNCOVER", "area", Area.all(MESH).toText()));
        assertThat(piece(0, 0).andReturn().getResponse().getContentAsByteArray())
                .as("a whole one is the original")
                .isEqualTo(pieces().getFirst());

        table.dm().delete(address() + "/fog").andExpect(status().isNoContent());
        table.player().get("/api/v1/images/" + image).andExpect(status().isOk());
        piece(0, 0).andExpect(status().isNotFound());
    }

    @Test
    void nothingOfWhatIsUnderTheFogGetsToAPlayer() throws Exception {
        cut(table.dm(), pieces());
        cover(false, false);
        assertThat(player.hears("FOG").at("/fog/backstage").isMissingNode()).isTrue();
        var goblin = UUID.randomUUID();
        assertDone(dm, tokenAt(goblin, Maps.creature("Trasgo emboscado", null), 950, 350));
        assertDone(dm, Map.of("type", "TAKE_TOKEN", "token", goblin));
        dm.tell(commands(), Map.of("type", "CARRY_TOKEN", "token", goblin, "x", 900, "y", 300));
        assertDone(dm, Map.of("type", "MOVE_TOKEN", "token", goblin, "x", 850, "y", 350, "version", 0));
        assertDone(dm, "/combat", Map.of("type", "JOIN_COMBAT", "tokens", List.of(goblin)));
        assertDone(dm, Map.of("type", "UNCOVER", "area", box(0, 0, 200, 200).toText(), "only", dmAsPlayer()), false);
        assertDone(dm, build(UUID.randomUUID(), 700, 0, 700, 600, false));
        assertDone(dm, text("Trampa del trasgo", 900, 350));

        assertDone(dm, Map.of("type", "POINT", "x", 1, "y", 1));
        player.hears("POINTED");
        assertThat(player.everything())
                .doesNotContain(goblin.toString())
                .doesNotContain("rasgo")
                .doesNotContain("WALL")
                .doesNotContain("backstage");
        table.player()
                .get(address())
                .andExpect(jsonPath("$.tokens", hasSize(0)))
                .andExpect(jsonPath("$.drawings", hasSize(0)))
                .andExpect(jsonPath("$.combat").doesNotExist())
                .andExpect(jsonPath("$.walls").doesNotExist())
                .andExpect(jsonPath("$.fog.backstage").doesNotExist())
                .andExpect(content().string(org.hamcrest.Matchers.not(containsString("rasgo"))));
        assertThat(ask(player, Map.of("type", "TAKE_TOKEN", "token", goblin))
                        .get("reason")
                        .asString())
                .isEqualTo("TOKEN_NOT_FOUND");

        assertDone(
                dm, Map.of("type", "UNCOVER", "area", box(800, 300, 1000, 400).toText()));

        player.hears("FOG");
        assertThat(player.hears("TOKEN").at("/token/id").asString()).isEqualTo(goblin.toString());
        assertThat(player.hears("DRAWING").at("/drawing/words").asString()).isEqualTo("Trampa del trasgo");
        assertThat(player.hears("COMBAT").at("/combat/fighters")).hasSize(1);

        assertDone(dm, Map.of("type", "COVER", "area", Area.all(MESH).toText()));

        player.hears("FOG");
        assertThat(player.hears("TOKEN_GONE").get("token").asString()).isEqualTo(goblin.toString());
        player.hears("DRAWINGS_GONE");
        assertThat(player.hears("COMBAT").has("combat")).isFalse();
    }

    @Test
    void theCharactersOpenTheMapAsTheyGoAndItStaysOpen() throws Exception {
        var door = UUID.randomUUID();
        assertDone(dm, build(UUID.randomUUID(), MIDDLE, 0, MIDDLE, 300, false));
        assertDone(dm, build(door, MIDDLE, 300, MIDDLE, 400, true));
        assertDone(dm, build(UUID.randomUUID(), MIDDLE, 400, MIDDLE, HEIGHT, false));
        var aldric = UUID.randomUUID();
        assertDone(
                dm,
                tokenAt(aldric, Maps.creature("Sir Aldric", table.player().id.value()), 250, 350));
        cut(table.dm(), pieces());
        cover(true, false).andExpect(status().isNoContent());

        assertThat(clearFor(table.player()).has(100, 100)).isTrue();
        assertThat(clearFor(table.player()).has(900, 100)).isFalse();
        assertThat(ask(player, move(aldric, 900, 350, 0)).get("reason").asString())
                .isEqualTo("NO_WAY_THERE");

        assertDone(dm, Map.of("type", "OPEN_DOOR", "door", door, "open", true));
        assertDone(player, move(aldric, 850, 350, 0));

        assertThat(clearFor(table.player()).has(1150, 50)).isTrue();
        var seen = table.player().get(address());
        seen.andExpect(jsonPath("$.fog.dim").exists());
        table.dm()
                .get(address())
                .andExpect(jsonPath("$.walls", hasSize(3)))
                .andExpect(jsonPath("$.walls[?(@.door == true)].open").value(true))
                .andExpect(jsonPath("$.fog.backstage.eyes").value(true))
                .andExpect(jsonPath("$.fog.backstage.dark").value(false));
        assertLike(pictureOf(piece(0, 0)).getRGB(100, 100), Color.RED);
        assertLike(pictureOf(piece(2, 0)).getRGB(1150 - 2 * Mesh.PIECE, 50), Color.BLUE);

        // In the dark, with a torch.
        cover(true, true).andExpect(status().isNoContent());
        assertThat(clearFor(table.player()).has(1150, 350)).isFalse();
        assertDone(player, Map.of("type", "CARRY_LIGHT", "token", aldric, "light", "LANTERN"));
        assertThat(clearFor(table.player()).has(1150, 350)).isTrue();
        table.player()
                .get(address())
                .andExpect(jsonPath("$.tokens[0].creature.light").value("LANTERN"));

        assertDone(dm, Map.of("type", "DEMOLISH", "walls", List.of(door)));
        table.dm().get(address()).andExpect(jsonPath("$.walls", hasSize(2)));
    }

    @Test
    void aPlayerCanSeeSomethingThatTheOthersDoNot() throws Exception {
        cut(table.dm(), pieces());
        cover(false, false);
        player.hears("FOG");
        var mine = box(100, 100, 300, 300);

        assertDone(
                dm,
                Map.of(
                        "type",
                        "UNCOVER",
                        "area",
                        mine.toText(),
                        "only",
                        table.player().id.value()));

        assertThat(player.hears("FOG").at("/fog/clear").asString()).isEqualTo(mine.toText());
        table.dm()
                .get(address())
                .andExpect(jsonPath("$.fog.clear").value(Area.none(MESH).toText()))
                .andExpect(jsonPath("$.fog.backstage.asides", hasSize(1)))
                .andExpect(jsonPath("$.fog.backstage.asides[0].area").value(mine.toText()));
        assertLike(pictureOf(piece(0, 0)).getRGB(200, 200), Color.RED);

        assertDone(
                dm,
                Map.of(
                        "type",
                        "COVER",
                        "area",
                        mine.toText(),
                        "only",
                        table.player().id.value()));
        table.dm().get(address()).andExpect(jsonPath("$.fog.backstage.asides", hasSize(0)));
        piece(0, 0).andExpect(status().isNotFound());
    }

    @Test
    void onlyTheDmCutsTheImageAndOnlyWithItsPieces() throws Exception {
        cut(table.player(), pieces()).andExpect(status().isForbidden());
        table.player()
                .put(address() + "/fog", Map.of("eyes", false, "dark", false))
                .andExpect(status().isForbidden());
        table.player().delete(address() + "/fog").andExpect(status().isForbidden());

        cut(table.dm(), pieces().subList(0, 5)).andExpect(jsonPath("$.reason").value("PIECES_NOT_VALID"));
        var other = new ArrayList<>(pieces());
        other.set(5, other.getFirst());
        cut(table.dm(), other).andExpect(jsonPath("$.reason").value("PIECES_NOT_VALID"));
        other.set(5, paint(1024, 512, 176, 88, "png"));
        cut(table.dm(), other).andExpect(jsonPath("$.reason").value("PIECES_NOT_VALID"));
        other.set(5, new byte[] {1, 2, 3});
        cut(table.dm(), other).andExpect(status().is4xxClientError());
        table.dm()
                .upload(
                        HttpMethod.PUT,
                        address() + "/pieces",
                        Map.of("pieces", new byte[] {1, 2, 3}),
                        Map.of("sizes", "2,99999"))
                .andExpect(jsonPath("$.reason").value("PIECES_NOT_VALID"));
        cover(false, false).andExpect(jsonPath("$.reason").value("NOT_IN_PIECES"));
    }

    @Test
    void thePiecesGoAwayWithTheMap() throws Exception {
        cut(table.dm(), pieces());
        assertThat(filesOfTheImage()).hasSize(8);

        table.dm().delete(address()).andExpect(status().isNoContent());
        table.dm().delete("/api/v1/trash/" + map).andExpect(status().isNoContent());

        assertThat(filesOfTheImage()).isEmpty();
    }

    private List<Path> filesOfTheImage() throws IOException {
        try (var files = Files.list(Path.of("target/test-images", table.id()))) {
            return files.filter(file -> file.getFileName().toString().startsWith(image))
                    .toList();
        }
    }

    // What each one asks for

    private String address() {
        return Maps.address(table.id()) + "/" + map;
    }

    private String commands() {
        return "/app/campaigns/" + table.id() + "/maps/" + map;
    }

    private ResultActions cover(boolean eyes, boolean dark) throws Exception {
        return table.dm().put(address() + "/fog", Map.of("eyes", eyes, "dark", dark));
    }

    private ResultActions piece(int column, int row) throws Exception {
        return table.player().get(address() + "/pieces/" + column + "/" + row);
    }

    private ResultActions cut(Browser who, List<byte[]> pieces) throws Exception {
        var all = new ByteArrayOutputStream();
        pieces.forEach(all::writeBytes);
        var sizes = pieces.stream().map(piece -> String.valueOf(piece.length)).collect(Collectors.joining(","));
        return who.upload(
                HttpMethod.PUT, address() + "/pieces", Map.of("pieces", all.toByteArray()), Map.of("sizes", sizes));
    }

    private JsonNode ask(Device who, Map<String, Object> command) throws Exception {
        return who.ask(commands(), command);
    }

    private void assertDone(Device who, Map<String, Object> command) throws Exception {
        assertDone(who, command, true);
    }

    private void assertDone(Device who, Map<String, Object> command, boolean done) throws Exception {
        var answer = ask(who, command);
        assertThat(answer.get("done").asBoolean()).as("%s: %s", command, answer).isEqualTo(done);
    }

    private void assertDone(Device who, String where, Map<String, Object> command) throws Exception {
        assertThat(who.ask(commands() + where, command).get("done").asBoolean())
                .as("%s", command)
                .isTrue();
    }

    /** The DM is not one of the players, so nothing can be only for them. */
    private UUID dmAsPlayer() {
        return table.dm().id.value();
    }

    private Area clearFor(Browser who) throws Exception {
        String text = JsonPath.read(who.get(address()).andReturn().getResponse().getContentAsString(), "$.fog.clear");
        return Area.read(MESH, text, null);
    }

    private static Map<String, Object> tokenAt(UUID id, Map<String, Object> creature, double x, double y) {
        var token = Maps.token(id, creature, false);
        token.put("x", x);
        token.put("y", y);
        return token;
    }

    private static Map<String, Object> move(UUID token, double x, double y, int version) {
        return Map.of("type", "MOVE_TOKEN", "token", token, "x", x, "y", y, "version", version);
    }

    private static Map<String, Object> build(
            UUID id, double fromX, double fromY, double toX, double toY, boolean door) {
        return Map.of(
                "type",
                "BUILD",
                "walls",
                List.of(Map.of(
                        "id", id, "fromX", fromX, "fromY", fromY, "toX", toX, "toY", toY, "door", door, "open",
                        false)));
    }

    private static Map<String, Object> text(String words, double x, double y) {
        return new HashMap<>(Map.of(
                "type",
                "DRAW",
                "id",
                UUID.randomUUID(),
                "kind",
                "TEXT",
                "points",
                List.of(x, y),
                "words",
                words,
                "colour",
                "RED",
                "thickness",
                "MEDIUM",
                "filled",
                false,
                "hidden",
                false));
    }

    private static Area box(double left, double top, double right, double bottom) {
        var painter = new Area.Painter(MESH);
        for (var row = 0; row < MESH.rows(); row++) {
            var middle = (row + 0.5) * MESH.cell();
            if (middle > top && middle < bottom) {
                painter.fill(row, left, right);
            }
        }
        return painter.done();
    }

    // The image

    private static List<byte[]> pieces() {
        var pieces = new ArrayList<byte[]>();
        for (var y = 0; y < HEIGHT; y += Mesh.PIECE) {
            for (var x = 0; x < WIDTH; x += Mesh.PIECE) {
                pieces.add(paint(x, y, Math.min(Mesh.PIECE, WIDTH - x), Math.min(Mesh.PIECE, HEIGHT - y), "jpeg"));
            }
        }
        return pieces;
    }

    private static byte[] paint(int left, int top, int width, int height, String format) {
        var picture = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        var brush = picture.createGraphics();
        brush.setColor(Color.RED);
        brush.fillRect(-left, -top, MIDDLE, HEIGHT);
        brush.setColor(Color.BLUE);
        brush.fillRect(MIDDLE - left, -top, MIDDLE, HEIGHT);
        brush.dispose();
        var bytes = new ByteArrayOutputStream();
        try {
            ImageIO.write(picture, format, bytes);
        } catch (IOException impossible) {
            throw new java.io.UncheckedIOException(impossible);
        }
        return bytes.toByteArray();
    }

    private static BufferedImage pictureOf(ResultActions answer) throws Exception {
        var content = answer.andExpect(status().isOk())
                .andExpect(content().contentType("image/jpeg"))
                .andReturn()
                .getResponse()
                .getContentAsByteArray();
        return ImageIO.read(new ByteArrayInputStream(content));
    }

    /** A JPEG never has exactly the same colour. */
    private static void assertLike(int rgb, Color expected) {
        var colour = new Color(rgb);
        assertThat(List.of(
                        Math.abs(colour.getRed() - expected.getRed()),
                        Math.abs(colour.getGreen() - expected.getGreen()),
                        Math.abs(colour.getBlue() - expected.getBlue())))
                .as("%s should be like %s", colour, expected)
                .allMatch(difference -> difference < 14);
    }
}
