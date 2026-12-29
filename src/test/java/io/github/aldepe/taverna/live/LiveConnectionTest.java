package io.github.aldepe.taverna.live;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import io.github.aldepe.taverna.Browser;
import io.github.aldepe.taverna.Campaigns;
import io.github.aldepe.taverna.Campaigns.Table;
import io.github.aldepe.taverna.IntegrationTest;
import io.github.aldepe.taverna.People;
import java.net.http.WebSocketHandshakeException;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.web.server.LocalServerPort;

/** Who can connect, what they can do with the connection and when they lose it. */
@IntegrationTest
class LiveConnectionTest {

    private static final int SIGNED_OUT = 4401;
    private static final int THROWN_OUT = 1008;

    @Autowired
    People people;

    @Autowired
    Campaigns campaigns;

    @LocalServerPort
    int port;

    private Table table;

    @BeforeEach
    void aCampaign() throws Exception {
        table = campaigns.withAPlayer();
    }

    @Test
    void eachOneSeesWhoIsHere() throws Exception {
        try (var dm = Device.of(table.dm(), port).enter(table.id())) {
            dm.seesHere("Nerea");
            var player = Device.of(table.player(), port).enter(table.id());
            dm.seesHere("Nerea", "Jon");
            player.seesHere("Nerea", "Jon");

            // Closing one of two devices is not leaving.
            var tablet = Device.of(table.player(), port).enter(table.id());
            dm.seesHere("Nerea", "Jon");
            player.vanish();
            dm.seesHere("Nerea", "Jon");
            tablet.vanish();
            dm.seesHere("Nerea");

            // Neither the address nor anything else of the account.
            assertThat(dm.everything()).doesNotContain("@");
        }
    }

    @Test
    void whoeverIsNotInTheCampaignDoesNotEnter() throws Exception {
        try (var stranger = Device.of(people.signedIn("Oier"), port);
                var dm = Device.of(table.dm(), port).enter(table.id())) {
            var answer = stranger.ask("/app/campaigns/" + table.id() + "/enter", Map.of());

            assertThat(answer.get("done").asBoolean()).isFalse();
            assertThat(answer.get("reason").asString()).isEqualTo("CAMPAIGN_NOT_FOUND");
            dm.seesHere("Nerea");
            assertThat(stranger.everything()).doesNotContain("Nerea").doesNotContain("PEOPLE");
        }
    }

    @Test
    void withoutASessionThereIsNoConnection() {
        assertThatThrownBy(() -> Device.plug(people.browser(), port, Map.of()))
                .cause()
                .isInstanceOfSatisfying(
                        WebSocketHandshakeException.class,
                        refusal ->
                                assertThat(refusal.getResponse().statusCode()).isEqualTo(401));
    }

    /** The browser says which website opens the connection, and that one cannot lie. */
    @Test
    void anotherWebsiteCannotConnect() {
        assertThatThrownBy(() -> Device.plug(table.player(), port, Map.of("Origin", "http://evil.example")))
                .cause()
                .isInstanceOfSatisfying(
                        WebSocketHandshakeException.class,
                        refusal ->
                                assertThat(refusal.getResponse().statusCode()).isEqualTo(403));
    }

    @Test
    void connectingNeedsTheHeaderOfTheForms() throws Exception {
        try (var device = Device.plug(table.player(), port, Map.of())) {
            device.write("CONNECT", Map.of("accept-version", "1.2"), "");

            assertThat(device.closedWith()).isEqualTo(THROWN_OUT);
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"/queue/news", "/user/{player}/queue/news", "/topic/anything"})
    void nobodyCanSpeakAsIfTheyWereTheServer(String destination) throws Exception {
        try (var dm = Device.of(table.dm(), port).enter(table.id());
                var intruder = Device.of(table.player(), port).enter(table.id())) {
            dm.seesHere("Nerea", "Jon");
            intruder.write(
                    "SEND",
                    Map.of(
                            "destination",
                            destination.replace("{player}", table.dm().id.toString())),
                    "{\"type\":\"OUT\"}");

            assertThat(intruder.closedWith()).isEqualTo(THROWN_OUT);
            dm.seesHere("Nerea");
            assertThat(dm.everything()).doesNotContain("OUT");
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"/queue/news", "/queue/**", "/user/{dm}/queue/news", "/topic/campaigns"})
    void nobodyCanListenToAnother(String destination) throws Exception {
        try (var intruder = Device.of(table.player(), port)) {
            intruder.write(
                    "SUBSCRIBE",
                    Map.of(
                            "id",
                            "x",
                            "destination",
                            destination.replace("{dm}", table.dm().id.toString())),
                    "");

            assertThat(intruder.closedWith()).isEqualTo(THROWN_OUT);
        }
    }

    @Test
    void whatIsNotUnderstoodGetsNoDetails() throws Exception {
        try (var device = Device.of(table.player(), port)) {
            device.write("ABRACADABRA", Map.of(), "");

            assertThat(device.reply().headers()).containsEntry("message", "Not understood");
            assertThat(device.everything()).doesNotContain("springframework").doesNotContain("Exception");
        }
    }

    @Test
    void whoeverIsTakenOutHearsNothingElse() throws Exception {
        try (var dm = Device.of(table.dm(), port).enter(table.id());
                var player = Device.of(table.player(), port).enter(table.id())) {
            dm.seesHere("Nerea", "Jon");
            table.dm()
                    .delete("/api/v1/campaigns/" + table.id() + "/players/" + table.player().id)
                    .andExpect(status().isNoContent());

            player.hears("OUT");
            dm.seesHere("Nerea");
            campaigns.join(table.id(), "Lucía");
            var words = player.everything().length();
            try (var other = Device.of(table.dm(), port).enter(table.id())) {
                other.seesHere("Nerea");
            }
            assertThat(player.everything()).hasSize(words);
            assertThat(player.ask("/app/campaigns/" + table.id() + "/enter", Map.of())
                            .get("done")
                            .asBoolean())
                    .isFalse();
        }
    }

    @Test
    void whenACampaignIsDeletedEverybodyIsTold() throws Exception {
        try (var player = Device.of(table.player(), port).enter(table.id())) {
            table.dm().delete("/api/v1/campaigns/" + table.id()).andExpect(status().isNoContent());

            player.hears("OUT");
        }
    }

    @Test
    void aSessionThatEndsTakesItsConnectionWithIt() throws Exception {
        Browser laptop = people.browser();
        People.signIn(laptop, table.player().email, People.PASSWORD).andExpect(status().isOk());
        try (var onLaptop = Device.of(laptop, port).enter(table.id());
                var onPhone = Device.of(table.player(), port).enter(table.id())) {
            String answer = table.player()
                    .get("/api/v1/account/sessions")
                    .andReturn()
                    .getResponse()
                    .getContentAsString();
            var other = JsonPath.<net.minidev.json.JSONArray>read(answer, "$[?(@.current == false)].id")
                    .getFirst();

            table.player().delete("/api/v1/account/sessions/" + other).andExpect(status().isNoContent());
            assertThat(onLaptop.closedWith()).isEqualTo(SIGNED_OUT);

            onPhone.enter(table.id());
            table.player().delete("/api/v1/session").andExpect(status().isNoContent());
            assertThat(onPhone.closedWith()).isEqualTo(SIGNED_OUT);
        }
    }

    @Test
    void whoeverSendsTooMuchLosesTheConnection() throws Exception {
        try (var device = Device.of(table.player(), port).enter(table.id())) {
            for (var i = 0; i < 400 && !device.isClosed(); i++) {
                device.write("SEND", Map.of("destination", "/app/nothing"), "{}");
            }
            assertThat(device.closedWith()).isEqualTo(THROWN_OUT);
        }
    }
}
