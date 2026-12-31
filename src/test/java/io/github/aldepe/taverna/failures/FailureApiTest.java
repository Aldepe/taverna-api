package io.github.aldepe.taverna.failures;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.matchesPattern;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import io.github.aldepe.taverna.Campaigns;
import io.github.aldepe.taverna.IntegrationTest;
import io.github.aldepe.taverna.People;
import io.github.aldepe.taverna.People.Person;
import io.github.aldepe.taverna.images.Pictures;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.web.servlet.ResultActions;

@IntegrationTest
class FailureApiTest {

    private static final String FAILURES = "/api/v1/failures";

    @Autowired
    People people;

    @Autowired
    Campaigns campaigns;

    @Autowired
    JdbcClient database;

    @Value("${taverna.images-dir}")
    Path images;

    private Person keeper;

    @BeforeEach
    void nothingHasFailed() throws Exception {
        database.sql("delete from failure").update();
        keeper = people.keeper("Álvaro");
    }

    private static Map<String, String> inTheBrowser(String message) {
        return Map.of("doing", "campanas/:id/mesa", "message", message, "trace", "");
    }

    private static String codeOf(ResultActions answer) throws Exception {
        return JsonPath.read(answer.andReturn().getResponse().getContentAsString(), "$.code");
    }

    @Test
    void whoeverSuffersItGetsACodeAndTheKeeperTheRest() throws Exception {
        var table = campaigns.withAPlayer();
        var address = "/api/v1/campaigns/" + table.id() + "/token-images";
        var answer = table.dm().upload(address, Map.of("image", Pictures.webp()), Map.of("name", "Esqueleto"));
        String image = JsonPath.read(answer.andReturn().getResponse().getContentAsString(), "$.id");
        // Somebody has been touching the folder.
        Files.delete(images.resolve(table.id()).resolve(image));

        var code = codeOf(table.dm()
                .get("/api/v1/images/" + image)
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.code").value(matchesPattern("\\w{4}")))
                .andExpect(content().string(not(containsString("NoSuchFile")))));
        assertThat(codeOf(table.dm().get("/api/v1/images/" + image))).isEqualTo(code);

        keeper.get(FAILURES)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].code").value(code))
                .andExpect(jsonPath("$[0].side").value("SERVER"))
                .andExpect(jsonPath("$[0].times").value(2))
                .andExpect(jsonPath("$[0].who").value("Nerea"))
                .andExpect(jsonPath("$[0].doing").value("GET /api/v1/images/{image}"))
                .andExpect(jsonPath("$[0].message").value(containsString("NoSuchFileException")))
                .andExpect(jsonPath("$[0].trace").value(containsString("DiskImageFiles.open")))
                .andExpect(jsonPath("$[0].seen").value(false));
    }

    @Test
    void whatFailsInABrowserIsToldTooAndCountedOnce() throws Exception {
        var player = people.signedIn("Jon");
        var code = codeOf(player.post(FAILURES, inTheBrowser("x is undefined")).andExpect(status().isCreated()));
        player.post(FAILURES, inTheBrowser("x is undefined"))
                .andExpect(jsonPath("$.code").value(code));
        player.post(FAILURES, inTheBrowser("The graphics card has gone")).andExpect(status().isCreated());

        keeper.get(FAILURES)
                .andExpect(jsonPath("$[*].message", contains("The graphics card has gone", "x is undefined")))
                .andExpect(jsonPath("$[*].times", contains(1, 2)))
                .andExpect(jsonPath("$[0].side").value("BROWSER"))
                .andExpect(jsonPath("$[0].who").value("Jon"));
    }

    @Test
    void whatHasBeenSeenAsksAgainWhenItComesBack() throws Exception {
        var player = people.signedIn("Jon");
        player.post(FAILURES, inTheBrowser("x is undefined"));
        keeper.put(FAILURES + "/seen", Map.of()).andExpect(status().isNoContent());
        keeper.get(FAILURES).andExpect(jsonPath("$[0].seen").value(true));

        player.post(FAILURES, inTheBrowser("x is undefined"));
        keeper.get(FAILURES)
                .andExpect(jsonPath("$[0].seen").value(false))
                .andExpect(jsonPath("$[0].times").value(2));
    }

    @Test
    void nobodyElseCanLookAtThem() throws Exception {
        var player = people.signedIn("Jon");
        player.get(FAILURES)
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.reason").value("ONLY_THE_KEEPER"));
        player.put(FAILURES + "/seen", Map.of()).andExpect(status().isForbidden());
        people.browser().get(FAILURES).andExpect(status().isUnauthorized());
        people.browser().post(FAILURES, inTheBrowser("From outside")).andExpect(status().isUnauthorized());
    }

    @Test
    void aBrowserThatFailsAllTheTimeStopsBeingListenedTo() throws Exception {
        var player = people.signedIn("Jon");
        for (var i = 0; i < 30; i++) {
            player.post(FAILURES, inTheBrowser("Again")).andExpect(status().isCreated());
        }
        player.post(FAILURES, inTheBrowser("Again")).andExpect(status().isTooManyRequests());
    }

    /** Nobody is waiting for an answer there, so it can only be known because of the log. */
    @Test
    void whatFailsInTheBackgroundIsWrittenDownToo() {
        LoggerFactory.getLogger("somewhere.else")
                .error("The copy could not be made", new IllegalStateException("The disk is full"));

        await().untilAsserted(() -> keeper.get(FAILURES)
                .andExpect(jsonPath("$[0].doing").value("The copy could not be made"))
                .andExpect(jsonPath("$[0].message").value(containsString("The disk is full"))));
    }

    @Test
    void whatHasNotFailedInAMonthIsForgotten() throws Exception {
        var player = people.signedIn("Jon");
        player.post(FAILURES, inTheBrowser("Long ago"));
        database.sql("update failure set last_at = now() - interval '31 days'").update();

        player.post(FAILURES, inTheBrowser("Now"));

        keeper.get(FAILURES).andExpect(jsonPath("$[*].message", contains("Now")));
    }
}
