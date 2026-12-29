package io.github.aldepe.taverna.campaigns;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import io.github.aldepe.taverna.Browser;
import io.github.aldepe.taverna.IntegrationTest;
import io.github.aldepe.taverna.Mailbox;
import io.github.aldepe.taverna.People;
import io.github.aldepe.taverna.People.Person;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.Executors;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpMethod;
import org.springframework.test.web.servlet.ResultActions;

@IntegrationTest
class CampaignApiTest {

    private static final String CAMPAIGNS = "/api/v1/campaigns";

    /** Enough for any of the requests, so that what refuses them is never the body. */
    private static final Map<String, Object> ANY_BODY =
            Map.of("name", "Otra", "description", "", "version", 0, "days", 7, "people", 5);

    @Autowired
    People people;

    @Autowired
    Mailbox mailbox;

    private Person dm;
    private Person player;
    private String campaign;

    @BeforeEach
    void aCampaignWithAPlayer() throws Exception {
        dm = people.signedIn("Nerea");
        player = people.signedIn("Jon");
        campaign = create(dm, "La sombra del faro");
        accept(player, invite(dm, campaign, 5)).andExpect(status().isOk());
    }

    /** The heart of it all: somebody new gets a link, creates an account and ends up sitting at the table. */
    @Test
    void aLinkIsEnoughToEndUpInTheCampaign() throws Exception {
        var invitation = invite(dm, campaign, 5);
        var email = "lucia-" + UUID.randomUUID() + "@example.com";
        var lucia = people.browser();
        lucia.post("/api/v1/invitations/preview", Map.of("invitation", invitation))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.campaign").value("La sombra del faro"))
                .andExpect(jsonPath("$.dm").value("Nerea"));

        lucia.post("/api/v1/sign-ups", Map.of("email", email, "invitation", invitation))
                .andExpect(status().isAccepted());
        var message = mailbox.lastFor(email);
        assertThat(message.link()).endsWith("." + invitation);
        lucia.post(
                        "/api/v1/accounts",
                        Map.of(
                                "secret",
                                message.secret(),
                                "invitation",
                                invitation,
                                "name",
                                "Lucía",
                                "password",
                                "tres tristes trasgos"))
                .andExpect(status().isCreated());
        accept(lucia, invitation)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.campaign").value(campaign));

        lucia.get(CAMPAIGNS)
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].role").value("PLAYER"))
                .andExpect(jsonPath("$[0].dm").value("Nerea"))
                .andExpect(jsonPath("$[0].players").value(2));
        dm.get(CAMPAIGNS + "/" + campaign)
                .andExpect(jsonPath("$.members[*].name", contains("Nerea", "Jon", "Lucía")))
                .andExpect(jsonPath("$.invitation.uses").value(1));
    }

    @ParameterizedTest
    @CsvSource({
        "GET, '', 404, 200",
        "PUT, '', 404, 403",
        "DELETE, '', 404, 403",
        "POST, /invitation, 404, 403",
        "DELETE, /invitation, 404, 403",
        "DELETE, /players/{player}, 404, 403",
        "DELETE, /membership, 404, 204"
    })
    void eachOneCanDoWhatTheirRoleAllows(String method, String path, int forStrangers, int forPlayers)
            throws Exception {
        var address = CAMPAIGNS + "/" + campaign + path.replace("{player}", player.id.toString());
        var stranger = people.signedIn("Oier");

        people.browser().send(HttpMethod.valueOf(method), address, ANY_BODY).andExpect(status().isUnauthorized());
        stranger.send(HttpMethod.valueOf(method), address, ANY_BODY).andExpect(status().is(forStrangers));
        player.send(HttpMethod.valueOf(method), address, ANY_BODY).andExpect(status().is(forPlayers));

        dm.get(CAMPAIGNS + "/" + campaign)
                .andExpect(jsonPath("$.name").value("La sombra del faro"))
                .andExpect(jsonPath("$.invitation").exists());
    }

    @Test
    void aCampaignOfOthersLooksLikeOneThatDoesNotExist() throws Exception {
        var stranger = people.signedIn("Oier");

        var ofOthers = stranger.get(CAMPAIGNS + "/" + campaign).andReturn().getResponse();
        var madeUp =
                stranger.get(CAMPAIGNS + "/" + UUID.randomUUID()).andReturn().getResponse();

        assertThat(ofOthers.getStatus()).isEqualTo(madeUp.getStatus()).isEqualTo(404);
        assertThat(withoutAddress(ofOthers.getContentAsString()))
                .isEqualTo(withoutAddress(madeUp.getContentAsString()));
    }

    @Test
    void thePlayersDoNotGetTheInvitationNorTheAddressOfAnybody() throws Exception {
        var invitation = invite(dm, campaign, 5);

        var answer = player.get(CAMPAIGNS + "/" + campaign)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.invitation").doesNotExist())
                .andReturn()
                .getResponse()
                .getContentAsString();

        assertThat(answer).doesNotContain(invitation).doesNotContain("@");
    }

    @Test
    void twoPeopleWhoEditAtOnceDoNotUndoEachOther() throws Exception {
        edit("El faro de Cabo Hondo", 0).andExpect(status().isNoContent());

        edit("La luz del faro", 0)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.reason").value("CHANGED_MEANWHILE"));

        dm.get(CAMPAIGNS + "/" + campaign)
                .andExpect(jsonPath("$.name").value("El faro de Cabo Hondo"))
                .andExpect(jsonPath("$.version").value(1));
    }

    @Test
    void theLastPlaceIsForOnePersonOnly() throws Exception {
        var invitation = invite(dm, campaign, 1);
        var lucia = people.signedIn("Lucía");
        var oier = people.signedIn("Oier");

        var answers =
                atTheSameTime(() -> statusOf(accept(lucia, invitation)), () -> statusOf(accept(oier, invitation)));

        assertThat(answers).containsExactlyInAnyOrder(200, 410);
        dm.get(CAMPAIGNS + "/" + campaign).andExpect(jsonPath("$.members", hasSize(3)));
    }

    @Test
    void twoTapsOnTheLinkCountAsOne() throws Exception {
        var invitation = invite(dm, campaign, 5);
        var lucia = people.signedIn("Lucía");

        var answers =
                atTheSameTime(() -> statusOf(accept(lucia, invitation)), () -> statusOf(accept(lucia, invitation)));

        assertThat(answers).containsOnly(200);
        dm.get(CAMPAIGNS + "/" + campaign)
                .andExpect(jsonPath("$.invitation.uses").value(1));
    }

    @Test
    void aCancelledInvitationIsOfNoUseToAnybody() throws Exception {
        var invitation = invite(dm, campaign, 5);
        dm.delete(CAMPAIGNS + "/" + campaign + "/invitation").andExpect(status().isNoContent());

        accept(people.signedIn("Oier"), invitation)
                .andExpect(status().isGone())
                .andExpect(jsonPath("$.reason").value("INVITATION_NOT_VALID"));
        people.browser()
                .post("/api/v1/invitations/preview", Map.of("invitation", invitation))
                .andExpect(status().isGone());
        people.browser()
                .post("/api/v1/sign-ups", Map.of("email", "oier@example.com", "invitation", invitation))
                .andExpect(status().isForbidden());
    }

    @Test
    void aPlayerWhoIsTakenOutLosesTheCampaignAtOnce() throws Exception {
        dm.delete(CAMPAIGNS + "/" + campaign + "/players/" + player.id).andExpect(status().isNoContent());

        player.get(CAMPAIGNS + "/" + campaign).andExpect(status().isNotFound());
        player.get(CAMPAIGNS).andExpect(jsonPath("$", hasSize(0)));
    }

    @Test
    void aDeletedCampaignIsGoneForEverybody() throws Exception {
        dm.delete(CAMPAIGNS + "/" + campaign).andExpect(status().isNoContent());

        dm.get(CAMPAIGNS + "/" + campaign).andExpect(status().isNotFound());
        player.get(CAMPAIGNS).andExpect(jsonPath("$", hasSize(0)));
    }

    @Test
    void anAccountIsNotDeletedWhileItIsTheDmOfSomething() throws Exception {
        delete(dm)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.reason").value("STILL_A_DM"));
        dm.get(CAMPAIGNS).andExpect(status().isOk());

        delete(player).andExpect(status().isNoContent());
        dm.get(CAMPAIGNS + "/" + campaign).andExpect(jsonPath("$.members", hasSize(1)));

        dm.delete(CAMPAIGNS + "/" + campaign).andExpect(status().isNoContent());
        delete(dm).andExpect(status().isNoContent());
    }

    private static String create(Browser browser, String name) throws Exception {
        return JsonPath.read(
                browser.post(CAMPAIGNS, Map.of("name", name, "description", ""))
                        .andExpect(status().isCreated())
                        .andReturn()
                        .getResponse()
                        .getContentAsString(),
                "$.id");
    }

    /** Gives back the secret of the link. */
    private static String invite(Browser browser, String campaign, int persons) throws Exception {
        String link = JsonPath.read(
                browser.post(CAMPAIGNS + "/" + campaign + "/invitation", Map.of("days", 7, "people", persons))
                        .andExpect(status().isCreated())
                        .andReturn()
                        .getResponse()
                        .getContentAsString(),
                "$.link");
        assertThat(link).startsWith("http://192.168.1.20:8100/unirse#");
        return link.split("#")[1];
    }

    private static ResultActions accept(Browser browser, String invitation) throws Exception {
        return browser.post("/api/v1/invitations/acceptance", Map.of("invitation", invitation));
    }

    private ResultActions edit(String name, int version) throws Exception {
        return dm.put(CAMPAIGNS + "/" + campaign, Map.of("name", name, "description", "", "version", version));
    }

    private static ResultActions delete(Browser browser) throws Exception {
        return browser.post("/api/v1/account/deletion", Map.of("password", People.PASSWORD));
    }

    private static int statusOf(ResultActions answer) {
        return answer.andReturn().getResponse().getStatus();
    }

    /** The address of the request is the only thing that may differ. */
    private static String withoutAddress(String problem) {
        return problem.replaceAll("\"instance\":\"[^\"]*\"", "");
    }

    @SafeVarargs
    private static List<Integer> atTheSameTime(Callable<Integer>... actions) throws Exception {
        try (var threads = Executors.newFixedThreadPool(actions.length)) {
            return threads.invokeAll(List.of(actions)).stream()
                    .map(answer -> {
                        try {
                            return answer.get();
                        } catch (Exception error) {
                            throw new AssertionError(error);
                        }
                    })
                    .toList();
        }
    }
}
