package io.github.aldepe.taverna.archive.infrastructure.rows;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.startsWith;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import io.github.aldepe.taverna.Browser;
import io.github.aldepe.taverna.IntegrationTest;
import io.github.aldepe.taverna.OldDatabase;
import io.github.aldepe.taverna.People;
import io.github.aldepe.taverna.archive.OldCampaigns;
import io.github.aldepe.taverna.archive.WholeCampaigns;
import io.github.aldepe.taverna.archive.WholeCampaigns.Whole;
import io.github.aldepe.taverna.archive.application.MoveCampaigns;
import io.github.aldepe.taverna.archive.infrastructure.rows.RowStore.Rows;
import io.github.aldepe.taverna.images.Pictures;
import io.github.aldepe.taverna.shared.CampaignId;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.time.Duration;
import java.time.Instant;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import javax.sql.DataSource;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.web.servlet.ResultActions;
import tools.jackson.databind.json.JsonMapper;

/** A campaign goes out in a file and comes in again, here or in another Taverna. */
@IntegrationTest
class MovedCampaignTest {

    @Autowired
    WholeCampaigns campaigns;

    @Autowired
    People people;

    @Autowired
    MoveCampaigns moveCampaigns;

    @Autowired
    OldCampaigns oldCampaigns;

    @Autowired
    JdbcClient database;

    @Autowired
    DataSource connections;

    @Autowired
    JsonMapper mapper;

    @Value("${taverna.images-dir}")
    Path images;

    @Value("${taverna.campaign-files.dir}")
    Path waiting;

    private Whole whole;

    @BeforeEach
    void aCampaign() throws Exception {
        whole = campaigns.create();
    }

    private Rows everythingIn(String campaign) {
        var rows = new Rows();
        new RowStore(database, mapper).collect(rows, "campaign", List.of(campaign), Set.of("trash"));
        return rows;
    }

    /** What the images are, without what they are called. */
    private List<Integer> picturesOf(String campaign) throws IOException {
        try (var all = Files.list(images.resolve(campaign))) {
            return all.map(MovedCampaignTest::digest).sorted().toList();
        }
    }

    private static int digest(Path file) {
        try {
            return Arrays.hashCode(Files.readAllBytes(file));
        } catch (IOException error) {
            throw new IllegalStateException(error);
        }
    }

    private static byte[] save(Whole whole) throws Exception {
        String file = idIn(whole.dm()
                .post(whole.address() + "/files", Map.of())
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.name").value(startsWith("La sombra del faro")))
                .andExpect(jsonPath("$.name").value(containsString(".taverna"))));
        return whole.dm()
                .get("/api/v1/campaign-files/" + file)
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Disposition", startsWith("attachment;")))
                .andReturn()
                .getResponse()
                .getContentAsByteArray();
    }

    private static String idIn(ResultActions answer) throws Exception {
        return JsonPath.read(answer.andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8), "$.id");
    }

    private static String send(Browser who, byte[] file) throws Exception {
        return idIn(who.sendFile("/api/v1/campaign-files", file).andExpect(status().isCreated()));
    }

    private static ResultActions sayYes(Browser who, String file) throws Exception {
        return who.post("/api/v1/campaign-files/" + file + "/campaign", Map.of());
    }

    private static String bring(Browser who, byte[] file) throws Exception {
        return idIn(sayYes(who, send(who, file)).andExpect(status().isCreated()));
    }

    @Test
    void itComesBackAsItWas() throws Exception {
        var before = everythingIn(whole.id());
        var file = save(whole);

        var preview = whole.dm().sendFile("/api/v1/campaign-files", file).andExpect(status().isCreated());
        preview.andExpect(jsonPath("$.name").value("La sombra del faro"))
                .andExpect(jsonPath("$.ours").value(true))
                .andExpect(jsonPath("$.contents.pages").value(before.of("page").size()))
                .andExpect(jsonPath("$.contents.maps").value(2))
                .andExpect(jsonPath("$.contents.characters").value(2))
                .andExpect(jsonPath("$.contents.ties").value(1))
                .andExpect(jsonPath("$.contents.notes").value(1))
                .andExpect(jsonPath("$.people[0].name").value("Nerea"))
                .andExpect(jsonPath("$.people[0].dm").value(true))
                .andExpect(jsonPath("$.people[1].name").value("Jon"))
                .andExpect(jsonPath("$.people[1].comesBack").value(true));
        var another = idIn(sayYes(whole.dm(), idIn(preview)).andExpect(status().isCreated()));

        assertThat(another).isNotEqualTo(whole.id());
        assertThat(Likeness.of(everythingIn(another))).isEqualTo(Likeness.of(before));
        assertThat(picturesOf(another)).isEqualTo(picturesOf(whole.id()));
        assertThat(rowsOf(everythingIn(whole.id())))
                .as("the other one is as it was")
                .isEqualTo(rowsOf(before));
        whole.player().get("/api/v1/campaigns/" + another + "/story").andExpect(status().isOk());
        whole.player().get("/api/v1/campaigns/" + another + "/heroes").andExpect(jsonPath("$.heroes", hasSize(1)));
    }

    private static Set<String> rowsOf(Rows rows) {
        return rows.tables().stream()
                .flatMap(table -> rows.of(table).stream().map(row -> table + row))
                .collect(Collectors.toSet());
    }

    @Test
    void whoeverBringsItIsItsDm() throws Exception {
        var another = bring(whole.player(), save(whole));
        var address = "/api/v1/campaigns/" + another;

        whole.player()
                .get(address)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.members", hasSize(1)))
                .andExpect(jsonPath("$.members[0].name").value("Jon"))
                .andExpect(jsonPath("$.members[0].role").value("DM"));
        whole.dm().get(address).andExpect(status().isNotFound());
        whole.player().get(address + "/notes").andExpect(jsonPath("$[0].text").value("El farero miente"));
        whole.player()
                .get(address + "/catalogue?kinds=MONSTER&own=true")
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].name").value("Trasgo tuerto"));
        assertThat(ownersIn(another))
                .as("nobody plays with what they had as a player")
                .isEmpty();
        assertThat(ownersIn(whole.id())).isNotEmpty();
    }

    private List<UUID> ownersIn(String campaign) {
        return database.sql("select owner_id from creature where campaign_id = :campaign and owner_id is not null")
                .param("campaign", UUID.fromString(campaign))
                .query(UUID.class)
                .list();
    }

    /** Somebody could write that anybody was in it, and that would put them in a campaign without asking them. */
    @Test
    void nobodyElseIsInAFileThatHasBeenTouched() throws Exception {
        var file = new ForgedFile(save(whole)).bytes();

        whole.dm()
                .sendFile("/api/v1/campaign-files", file)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.ours").value(false))
                .andExpect(jsonPath("$.people[1].comesBack").value(false));
        var another = bring(whole.dm(), file);

        whole.player().get("/api/v1/campaigns/" + another).andExpect(status().isNotFound());
        whole.dm().get("/api/v1/campaigns/" + another).andExpect(jsonPath("$.members", hasSize(1)));
        whole.dm()
                .get("/api/v1/campaigns/" + another + "/notes")
                .andExpect(jsonPath("$[0].text").value("El farero miente"));
    }

    /** In another Taverna there is nobody of the ones that were in it, and its DM has not written anything. */
    @Test
    void itGoesToAnotherTaverna() throws Exception {
        var file = new ForgedFile(save(whole)).bytes();
        var stranger = people.signedIn("Vera");

        var another = bring(stranger, file);

        var address = "/api/v1/campaigns/" + another;
        stranger.get(address + "/story").andExpect(status().isOk());
        stranger.get(address + "/heroes").andExpect(jsonPath("$.heroes", hasSize(1)));
        String monster = JsonPath.read(
                stranger.get(address + "/catalogue?kinds=MONSTER&own=true")
                        .andExpect(jsonPath("$", hasSize(1)))
                        .andReturn()
                        .getResponse()
                        .getContentAsString(StandardCharsets.UTF_8),
                "$[0].id");
        assertThat(monster).isNotEqualTo(whole.the("monster").toString());
        assertThat(files("of-" + stranger.id)).as("the face of the monster").hasSize(1);
        assertThat(Likeness.of(everythingIn(another)).keySet())
                .as("only what was of the others is missing")
                .containsExactlyInAnyOrderElementsOf(everythingIn(whole.id()).tables().stream()
                        .filter(table -> !Set.of(
                                        "page_reader",
                                        "piece_reader",
                                        "tie_reader",
                                        "session_guest",
                                        "fog_aside",
                                        "roll")
                                .contains(table))
                        .toList());
    }

    private List<String> files(String folder) throws IOException {
        try (var all = Files.list(images.resolve(folder))) {
            return all.map(file -> file.getFileName().toString()).toList();
        }
    }

    static Stream<Arguments> nonsense() {
        var another = UUID.randomUUID().toString();
        return Stream.of(
                Arguments.of("without the rows", change(file -> file.without("rows.json"))),
                Arguments.of("without saying what it is", change(file -> file.without("taverna.json"))),
                Arguments.of("without a seal", change(file -> file.without("seal"))),
                Arguments.of(
                        "of something else", change(file -> file.about(it -> it.replace("taverna-campaign-1", "x")))),
                Arguments.of(
                        "without anybody",
                        change(file -> file.about(it -> it.replaceAll("\"people\":\\[.*?]", "\"people\":[]")))),
                Arguments.of(
                        "with people without a name",
                        change(file -> file.about(it -> it.replaceAll("\"account\":\"[^\"]*\"", "\"account\":null")))),
                Arguments.of(
                        "with a session",
                        change(file -> file.rows(
                                it -> it.replaceFirst("\\{", "{\"spring_session\":[{\"primary_key\":\"x\"}],")))),
                Arguments.of(
                        "with a table that does not exist",
                        change(file -> file.rows(it -> it.replaceFirst("\\{", "{\"nothing\":[{\"id\":\"x\"}],")))),
                Arguments.of("that is not a list", change(file -> file.rows(it -> "[1, 2]"))),
                Arguments.of("cut in half", change(file -> file.rows(it -> it.substring(0, it.length() / 2)))),
                Arguments.of(
                        "with two campaigns",
                        change(file -> file.rows(it ->
                                it.replaceFirst("\"campaign\":\\[", "\"campaign\":[{\"id\":\"" + another + "\"},")))),
                Arguments.of(
                        "with a number that is not one",
                        change(file ->
                                file.rows(it -> it.replace("\"grid_size\":", "\"grid_size\":\"many\",\"was\":")))),
                Arguments.of(
                        "with a kind of page that does not exist",
                        change(file -> file.rows(it -> it.replace("\"kind\":\"SCENE\"", "\"kind\":\"NOVEL\"")))),
                Arguments.of(
                        "with a sheet that makes no sense",
                        change(file ->
                                file.rows(it -> it.replaceAll("\"build\":\\{", "\"build\":{\"classes\":7,\"was\":")))),
                Arguments.of(
                        "with more walls than anybody could build",
                        change(file -> file.rows(MovedCampaignTest::fullOfWalls))),
                Arguments.of(
                        "with an identifier written in another way",
                        change(file -> file.rows(it -> Pattern.compile("(\"map_id\":\")([^\"]+)")
                                .matcher(it)
                                .replaceFirst(id -> id.group(1) + id.group(2).toUpperCase(Locale.ROOT))))),
                Arguments.of("with a page inside of itself", change(file -> file.rows(MovedCampaignTest::goRound))),
                Arguments.of(
                        "with a page instead of an image",
                        change(file -> file.images(
                                it -> "<html><script>alert(1)</script></html>".getBytes(StandardCharsets.UTF_8)))),
                Arguments.of("with other images", change(file -> file.images(it -> Pictures.png(9, 9)))),
                Arguments.of(
                        "with something changed by somebody careless",
                        change(file -> file.carelessly().rows(it -> it.replace("Trasgo", "Ogro")))));
    }

    /** Each one is one more thing to look around in every move. */
    private static String fullOfWalls(String rows) {
        var wall = Pattern.compile("\"wall\":\\[\\s*(\\{[^{}]*})").matcher(rows);
        assertThat(wall.find()).isTrue();
        var one = wall.group(1);
        var many = Stream.generate(() -> one.replaceFirst("\"id\":\"[^\"]+\"", "\"id\":\"" + UUID.randomUUID() + "\""))
                .limit(2001)
                .collect(Collectors.joining(","));
        return rows.replace(one, many);
    }

    /** The cave is in the lighthouse, and now the lighthouse is in the cave. */
    private static String goRound(String rows) {
        var cave = Pattern.compile("\\{[^{}]*\"title\":\"La cueva de la marea\"[^{}]*}")
                .matcher(rows);
        assertThat(cave.find()).isTrue();
        var caveId = textIn(cave.group(), "id");
        var lighthouse = textIn(cave.group(), "parent_id");
        return Pattern.compile("\\{[^{}]*\"id\":\"" + lighthouse + "\"[^{}]*}")
                .matcher(rows)
                .replaceFirst(row -> Matcher.quoteReplacement(
                        row.group().replaceFirst("\"parent_id\":null", "\"parent_id\":\"" + caveId + "\"")));
    }

    private static String textIn(String row, String column) {
        var value = Pattern.compile("\"" + column + "\":\"([^\"]+)\"").matcher(row);
        assertThat(value.find()).isTrue();
        return value.group(1);
    }

    @FunctionalInterface
    interface Change {
        ForgedFile of(ForgedFile file) throws Exception;
    }

    private static Change change(Change change) {
        return change;
    }

    @ParameterizedTest(name = "a file {0}")
    @MethodSource("nonsense")
    void nothingStaysOfAFileThatIsNotGood(String what, Change change) throws Exception {
        nothingStaysOf(change, "FILE_NOT_VALID");
    }

    private void nothingStaysOf(Change change, String reason) throws Exception {
        var file = change.of(new ForgedFile(save(whole))).bytes();
        var campaignsBefore = count("campaign");
        var imagesBefore = count("image");
        var foldersBefore = files(".");

        var answer = whole.dm().sendFile("/api/v1/campaign-files", file);
        if (answer.andReturn().getResponse().getStatus() == 201) {
            answer = sayYes(whole.dm(), idIn(answer));
        }

        answer.andExpect(status().is4xxClientError())
                .andExpect(jsonPath("$.reason").value(reason));
        assertThat(count("campaign")).isEqualTo(campaignsBefore);
        assertThat(count("image")).isEqualTo(imagesBefore);
        assertThat(files(".")).isEqualTo(foldersBefore);
    }

    static Stream<Arguments> tooMuch() {
        return Stream.of(
                Arguments.of(
                        "with a million things",
                        change(file -> file.rows(it -> "{\"wall\":" + things(1_000_000) + "}"))),
                Arguments.of(
                        "with a thing that does not end",
                        change(file -> file.rows(it -> "{\"wall\":[{\"id\":" + things(1_000_000) + "}]}"))),
                Arguments.of(
                        "with a lot of nothing", change(file -> file.rows(it -> it + " ".repeat(49 * 1024 * 1024)))));
    }

    /** They are very few bytes in a file, and a lot in the memory. */
    private static String things(int howMany) {
        return "[" + "{},".repeat(howMany) + "{}]";
    }

    @ParameterizedTest(name = "a file {0}")
    @MethodSource("tooMuch")
    void nobodyFillsTheMemoryWithAFile(String what, Change change) throws Exception {
        nothingStaysOf(change, "FILE_TOO_BIG");
    }

    /** It would be a file that cannot come back, and whoever has it would not know until they needed it. */
    @Test
    void whatCouldNotComeBackIsNotSaved() throws Exception {
        database.sql("""
                        insert into wall (id, map_id, from_x, from_y, to_x, to_y, kind, open)
                        select gen_random_uuid(), :map, i, 0, i, 9, 'WALL', false from generate_series(1, 200000) i
                        """).param("map", whole.the("map")).update();
        try {
            whole.dm()
                    .post(whole.address() + "/files", Map.of())
                    .andExpect(status().is4xxClientError())
                    .andExpect(jsonPath("$.reason").value("FILE_TOO_BIG"));
        } finally {
            database.sql("delete from wall where map_id = :map")
                    .param("map", whole.the("map"))
                    .update();
        }
    }

    private int count(String table) {
        return database.sql("select count(*) from " + table)
                .query(Integer.class)
                .single();
    }

    @ParameterizedTest
    @MethodSource("notEvenAZip")
    void whatIsNotAFileOfTavernaIsNotOpened(byte[] content) throws Exception {
        whole.dm()
                .sendFile("/api/v1/campaign-files", content)
                .andExpect(status().is4xxClientError())
                .andExpect(jsonPath("$.reason").value("FILE_NOT_VALID"));
    }

    static Stream<byte[]> notEvenAZip() {
        return Stream.of(
                new byte[] {1, 2, 3}, new byte[100_000], Pictures.webp(), "PK".getBytes(StandardCharsets.UTF_8));
    }

    @Test
    void aLaterVersionKnowsMore() throws Exception {
        var file = new ForgedFile(save(whole))
                .about(it -> it.replaceAll("\"schema\":\\d+", "\"schema\":999"))
                .bytes();

        whole.dm()
                .sendFile("/api/v1/campaign-files", file)
                .andExpect(status().is4xxClientError())
                .andExpect(jsonPath("$.reason").value("FILE_TOO_NEW"));
    }

    /** With the identifiers of another campaign, which somebody can know if they play in it. */
    @Test
    void aFileCannotReachAnotherCampaign() throws Exception {
        var victim = campaigns.create();
        var before = rowsOf(everythingIn(victim.id()));
        var original = save(whole);
        for (var thing : List.of("campaign", "map", "hero", "scene", "monster", "token-image")) {
            var file = new ForgedFile(original)
                    .rows(it ->
                            it.replace("\"id\":\"" + whole.the(thing) + "\"", "\"id\":\"" + UUID.randomUUID() + "\""))
                    .rows(it -> it.replace(
                            whole.the(thing).toString(), victim.the(thing).toString()))
                    .bytes();

            var arrived = whole.dm().sendFile("/api/v1/campaign-files", file);
            if (arrived.andReturn().getResponse().getStatus() == 201) {
                sayYes(whole.dm(), idIn(arrived));
            }

            assertThat(rowsOf(everythingIn(victim.id()))).as(thing).isEqualTo(before);
        }
    }

    @Test
    void onlyItsDmSavesIt() throws Exception {
        whole.player().post(whole.address() + "/files", Map.of()).andExpect(status().isForbidden());
        people.signedIn("Vera").post(whole.address() + "/files", Map.of()).andExpect(status().isNotFound());
    }

    @Test
    void nobodyTakesTheFileOfSomebodyElse() throws Exception {
        var ready = idIn(whole.dm().post(whole.address() + "/files", Map.of()));
        whole.player().get("/api/v1/campaign-files/" + ready).andExpect(status().isNotFound());
        sayYes(whole.player(), ready).andExpect(status().isNotFound());

        var arrived = send(whole.dm(), save(whole));
        sayYes(whole.player(), arrived).andExpect(status().isNotFound());
    }

    @Test
    void anHourLaterItIsNotThere() throws Exception {
        var ready = idIn(whole.dm().post(whole.address() + "/files", Map.of()));
        moveCampaigns.forgetTheOldOnes();
        whole.dm().get("/api/v1/campaign-files/" + ready).andExpect(status().isOk());

        var file = waiting.resolve(whole.dm().id.toString()).resolve(ready);
        Files.setLastModifiedTime(file, FileTime.from(Instant.now().minus(Duration.ofMinutes(61))));
        moveCampaigns.forgetTheOldOnes();

        whole.dm()
                .get("/api/v1/campaign-files/" + ready)
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.reason").value("FILE_NOT_FOUND"));
    }

    @Test
    void theInvitationAndTheTrashStay() throws Exception {
        whole.dm()
                .post(whole.address() + "/invitation", Map.of("days", 7, "people", 5))
                .andExpect(status().is2xxSuccessful());
        whole.dm().delete(whole.address() + "/pages/" + whole.the("cave")).andExpect(status().isNoContent());

        var text = new String(new ForgedFile(save(whole)).part("rows.json"), StandardCharsets.UTF_8);

        assertThat(text)
                .doesNotContain("campaign_invitation", "\"trash\"", "La cueva de la marea")
                .doesNotContain(whole.dm().email, whole.player().email, "{bcrypt}", "argon2");
    }

    /** From when the tokens did not have a creature yet, and the squares were in feet. */
    @Test
    void anOldOneIsBroughtUpToDate(@TempDir Path pictures) throws Exception {
        var old = new OldDatabase("old_campaign", connections, "5");
        var campaign = UUID.randomUUID();
        var image = UUID.randomUUID();
        var map = UUID.randomUUID();
        var picture = Pictures.webp();
        for (var person : List.of(whole.dm(), whole.player())) {
            old.insert(
                    "account",
                    "id, email, name, password_hash, created_at",
                    "'%s', '%s', '%s', 'x', now()".formatted(person.id, person.email, person.name));
        }
        old.insert(
                "campaign",
                "id, name, description, created_at, version",
                "'%s', 'La costa vieja', '', now(), 0".formatted(campaign));
        old.insert(
                "campaign_member",
                "campaign_id, account_id, role, joined_at",
                "'%1$s', '%2$s', 'DM', now()), ('%1$s', '%3$s', 'PLAYER', now()"
                        .formatted(campaign, whole.dm().id, whole.player().id));
        old.insert(
                "image",
                "id, campaign_id, kind, name, format, width, height, bytes, uploaded_at",
                "'%s', '%s', 'MAP', 'La costa', 'WEBP', 40, 24, %d, now()".formatted(image, campaign, picture.length));
        old.insert(
                "battle_map",
                "id, campaign_id, name, image_id, width, height, grid_kind, grid_size, grid_x, grid_y, grid_visible,"
                        + " grid_feet, created_at, version",
                "'%s', '%s', 'La costa', '%s', 40, 24, 'SQUARE', 10, 0, 0, true, 5, now(), 0"
                        .formatted(map, campaign, image));
        old.insert(
                "token",
                "id, map_id, name, image_id, x, y, size, rotation, owner_id, hidden, version",
                "'%s', '%s', 'Sir Aldric', null, 3, 4, 2, 90, '%s', false, 7"
                        .formatted(UUID.randomUUID(), map, whole.player().id));
        var folder = Files.createDirectories(pictures.resolve(campaign.toString()));
        Files.write(folder.resolve(image.toString()), picture);
        Files.write(folder.resolve(image + "-small"), picture);

        try (var connection = connections.getConnection()) {
            var usual = connection.getSchema();
            connection.setSchema("old_campaign");
            try {
                var brought = oldCampaigns.bring(connection, pictures, new CampaignId(campaign), whole.player().id);

                assertThat(brought.name()).isEqualTo("La costa vieja");
                assertThat(brought.dm()).isEqualTo(whole.dm().id);
                var address = "/api/v1/campaigns/" + brought.campaign();
                whole.player()
                        .get(address + "/characters")
                        .andExpect(jsonPath("$.characters[0].name").value("Sir Aldric"));
                whole.dm()
                        .get(address + "/maps")
                        .andExpect(jsonPath("$[0].name").value("La costa"));
            } finally {
                connection.setSchema(usual);
            }
        }
        assertThat(database.sql("select nspname from pg_namespace where nspname like 'arrival%'")
                        .query(String.class)
                        .list())
                .as("the corner where it was updated is not there any more")
                .isEmpty();
    }
}
