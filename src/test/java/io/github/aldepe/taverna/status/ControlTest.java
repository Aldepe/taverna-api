package io.github.aldepe.taverna.status;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import io.github.aldepe.taverna.Campaigns;
import io.github.aldepe.taverna.IntegrationTest;
import io.github.aldepe.taverna.live.Device;
import java.time.Duration;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/** What the scripts of the PC ask for, without being signed in. */
@IntegrationTest
class ControlTest {

    private static final String PEOPLE = "/api/v1/control/people";
    private static final String CLOSING = "/api/v1/control/closing";
    private static final String HEADER = "X-Taverna-Control";
    /** The one in the settings of the tests. */
    private static final String SECRET = "only-for-the-tests";

    @Autowired
    MockMvc mvc;

    @Autowired
    Campaigns campaigns;

    @LocalServerPort
    int port;

    private static MockHttpServletRequestBuilder close(String body) {
        return post(CLOSING).contentType(MediaType.APPLICATION_JSON).content(body);
    }

    @Test
    void everybodyInsideIsToldThatItCloses() throws Exception {
        var table = campaigns.withAPlayer();
        try (var dm = Device.of(table.dm(), port).enter(table.id());
                var tablet = Device.of(table.dm(), port).enter(table.id());
                var player = Device.of(table.player(), port).enter(table.id())) {
            mvc.perform(get(PEOPLE).header(HEADER, SECRET))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.people.length()").value(2))
                    .andExpect(jsonPath("$.people[0]").value("Jon"))
                    .andExpect(jsonPath("$.people[1]").value("Nerea"));

            mvc.perform(close("{\"seconds\": 60, \"comesBack\": true}").header(HEADER, SECRET))
                    .andExpect(status().isNoContent());

            for (var device : new Device[] {dm, tablet, player}) {
                var heard = device.hears("CLOSING");
                assertThat(heard.get("comesBack").asBoolean()).isTrue();
                assertThat(Duration.between(
                                Instant.now(), Instant.parse(heard.get("at").asString())))
                        .isBetween(Duration.ofSeconds(50), Duration.ofSeconds(61));
            }
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "wrong", "only-for-the-test"})
    void withoutTheSecretThereIsNothingThere(String shown) throws Exception {
        mvc.perform(get(PEOPLE).header(HEADER, shown))
                .andExpect(status().isNotFound())
                .andExpect(content().string(not(containsString("people"))));
        mvc.perform(close("{\"seconds\": 0, \"comesBack\": false}").header(HEADER, shown))
                .andExpect(status().isNotFound());
        mvc.perform(get(PEOPLE)).andExpect(status().isNotFound());
    }

    /** Not even with the secret, if it comes through the tunnel or from another network. */
    @Test
    void fromOutsideThereIsNothingEither() throws Exception {
        mvc.perform(get(PEOPLE).header(HEADER, SECRET).header("X-Forwarded-For", "203.0.113.7"))
                .andExpect(status().isNotFound());
        mvc.perform(get(PEOPLE).header(HEADER, SECRET).with(request -> {
                    request.setRemoteAddr("203.0.113.7");
                    return request;
                }))
                .andExpect(status().isNotFound());
    }

    @Test
    void whatMakesNoSenseIsRefused() throws Exception {
        mvc.perform(close("{\"seconds\": -5, \"comesBack\": false}").header(HEADER, SECRET))
                .andExpect(status().isBadRequest());
    }
}
