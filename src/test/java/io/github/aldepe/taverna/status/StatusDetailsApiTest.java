package io.github.aldepe.taverna.status;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.greaterThan;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import io.github.aldepe.taverna.Campaigns;
import io.github.aldepe.taverna.IntegrationTest;
import io.github.aldepe.taverna.People;
import io.github.aldepe.taverna.People.Person;
import io.github.aldepe.taverna.live.Device;
import io.github.aldepe.taverna.status.application.KeepBeating;
import io.github.aldepe.taverna.status.application.RecordServerStart;
import io.github.aldepe.taverna.status.application.TakePulse;
import java.time.Duration;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.jdbc.core.simple.JdbcClient;

@IntegrationTest
class StatusDetailsApiTest {

    private static final String DETAILS = "/api/v1/status/details";
    private static final String TROUBLES = "/api/v1/status/troubles";

    @Autowired
    People people;

    @Autowired
    Campaigns campaigns;

    @Autowired
    TakePulse takePulse;

    @Autowired
    KeepBeating heart;

    @Autowired
    RecordServerStart start;

    @Autowired
    JdbcClient database;

    @LocalServerPort
    int port;

    private Person keeper;

    @BeforeEach
    void nothingHasHappened() throws Exception {
        database.sql("delete from pulse").update();
        database.sql("delete from failure").update();
        keeper = people.keeper("Álvaro");
    }

    @Test
    void theKeeperSeesHowItGoes() throws Exception {
        takePulse.execute();

        keeper.get(DETAILS)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.now.speed.answers").value(greaterThan(0)))
                .andExpect(jsonPath("$.now.speed.half").value(greaterThan(0.0)))
                .andExpect(jsonPath("$.now.memory").value(greaterThan(1_000_000)))
                .andExpect(jsonPath("$.now.freeDisk").isNumber())
                .andExpect(jsonPath("$.now.databaseSize").value(greaterThan(1_000_000)))
                .andExpect(jsonPath("$.lastDay", hasSize(1)))
                .andExpect(jsonPath("$.lastDay[0].here").value(0))
                .andExpect(jsonPath("$.people", empty()))
                // It is only for this PC, so there is no door to look at.
                .andExpect(jsonPath("$.outside").doesNotExist());
    }

    @Test
    void nobodyElseDoes() throws Exception {
        var player = people.signedIn("Jon");

        for (var address : new String[] {DETAILS, TROUBLES}) {
            player.get(address)
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.reason").value("ONLY_THE_KEEPER"));
            people.browser().get(address).andExpect(status().isUnauthorized());
        }
    }

    @Test
    void eachDeviceSaysHowItGoesForIt() throws Exception {
        var table = campaigns.withAPlayer();
        try (var dm = Device.of(table.dm(), port).enter(table.id());
                var player = Device.of(table.player(), port).enter(table.id())) {
            assertThat(dm.ask("/app/comfort", Map.of("frames", 58, "delay", 12))
                            .get("done")
                            .asBoolean())
                    .isTrue();
            player.ask("/app/comfort", Map.of("delay", 340));
            assertThat(player.ask("/app/comfort", Map.of("delay", -1))
                            .get("done")
                            .asBoolean())
                    .isFalse();
            takePulse.execute();

            keeper.get(DETAILS)
                    .andExpect(jsonPath("$.people", hasSize(2)))
                    .andExpect(jsonPath("$.people[?(@.name == 'Nerea')].frames", contains(58)))
                    .andExpect(jsonPath("$.people[?(@.name == 'Nerea')].delay", contains(12)))
                    .andExpect(jsonPath("$.people[?(@.name == 'Jon')].frames", empty()))
                    .andExpect(jsonPath("$.people[?(@.name == 'Jon')].delay", contains(340)))
                    .andExpect(jsonPath("$.lastDay[-1].here").value(2));
        }
        // Whoever has gone is not there, and neither is what they said.
        var gone = Instant.now().plus(Duration.ofSeconds(10));
        while (Instant.now().isBefore(gone) && !peopleOf(keeper).equals("[]")) {
            Thread.sleep(50);
        }
        assertThat(peopleOf(keeper)).isEqualTo("[]");
    }

    private static String peopleOf(Person keeper) throws Exception {
        return JsonPath.parse(keeper.get(DETAILS).andReturn().getResponse().getContentAsString())
                .read("$.people")
                .toString();
    }

    @Test
    void onlyWhatEndedWithoutSayingGoodbyeIsAFall() throws Exception {
        database.sql("delete from server_start").update();
        start.execute();
        heart.stillHere();
        heart.goodbye();
        start.execute();
        keeper.get(DETAILS).andExpect(jsonPath("$.falls", empty()));

        heart.stillHere();
        var seen = database.sql("select max(last_seen_at) from server_start")
                .query(OffsetDateTime.class)
                .single();
        start.execute();

        keeper.get(DETAILS)
                .andExpect(jsonPath("$.falls", hasSize(1)))
                .andExpect(jsonPath("$.falls[0].at").value(seen.toInstant().toString()));
    }

    @Test
    void whatIsFromLongAgoIsForgotten() throws Exception {
        database.sql("""
                        insert into pulse select now() - interval '31 days', 1, 1, 1, 1, 0, 0, 0, 0, 0, 0
                        union all select now() - interval '25 hours', 1, 1, 1, 1, 0, 0, 0, 0, 0, 0
                        """).update();
        takePulse.execute();

        assertThat(database.sql("select count(*) from pulse")
                        .query(Integer.class)
                        .single())
                .isEqualTo(2);
        keeper.get(DETAILS).andExpect(jsonPath("$.lastDay", hasSize(1)));
    }

    @Test
    void aFailureAsksToBeLookedAt() throws Exception {
        keeper.get(TROUBLES).andExpect(jsonPath("$[*].kind", not(hasItem("FAILURES"))));

        people.signedIn("Jon")
                .post("/api/v1/failures", Map.of("doing", "mesa", "message", "x is undefined", "trace", ""));
        keeper.get(TROUBLES).andExpect(jsonPath("$[*].kind", hasItem("FAILURES")));
        takePulse.execute();
        keeper.get(DETAILS).andExpect(jsonPath("$.lastDay[-1].failures").value(1));

        keeper.put("/api/v1/failures/seen", Map.of());
        keeper.get(TROUBLES).andExpect(jsonPath("$[*].kind", not(hasItem("FAILURES"))));
    }

    @Test
    void eachRequestHasItsMark() throws Exception {
        keeper.get(DETAILS).andExpect(header().exists("X-Request-Id"));
    }
}
