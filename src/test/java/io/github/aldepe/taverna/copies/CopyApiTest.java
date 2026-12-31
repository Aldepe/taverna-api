package io.github.aldepe.taverna.copies;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import io.github.aldepe.taverna.Campaigns;
import io.github.aldepe.taverna.IntegrationTest;
import io.github.aldepe.taverna.People;
import io.github.aldepe.taverna.copies.application.ContentMarkPort;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

/** The server of the tests has not been opened with the scripts, so it cannot make any. The smoke test does. */
@IntegrationTest
class CopyApiTest {

    private static final String COPIES = "/api/v1/copies";

    @Autowired
    People people;

    @Autowired
    Campaigns campaigns;

    @Autowired
    ContentMarkPort mark;

    @Test
    void withoutTheScriptsItSaysThatItCannot() throws Exception {
        var keeper = people.keeper("Álvaro");

        keeper.get(COPIES)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.possible").value(false))
                .andExpect(jsonPath("$.copies").isEmpty());
        keeper.post(COPIES, Map.of())
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.reason").value("COPIES_NOT_POSSIBLE"));
    }

    @Test
    void theyAreOnlyForTheKeeper() throws Exception {
        var player = people.signedIn("Jon");
        player.get(COPIES).andExpect(status().isForbidden());
        player.post(COPIES, Map.of()).andExpect(status().isForbidden());
        people.browser().get(COPIES).andExpect(status().isUnauthorized());
    }

    /** The database counts what each connection has done a moment later. */
    @Test
    void theMarkChangesWithWhatHasToBeInACopy() throws Exception {
        var before = mark.read();
        campaigns.withAPlayer();

        await().untilAsserted(() -> assertThat(mark.read()).isNotEqualTo(before));
    }
}
