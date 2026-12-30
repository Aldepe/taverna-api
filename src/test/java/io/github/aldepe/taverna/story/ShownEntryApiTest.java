package io.github.aldepe.taverna.story;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import io.github.aldepe.taverna.Campaigns;
import io.github.aldepe.taverna.Campaigns.Table;
import io.github.aldepe.taverna.IntegrationTest;
import io.github.aldepe.taverna.live.Device;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.web.server.LocalServerPort;

@IntegrationTest
class ShownEntryApiTest {

    @Autowired
    Campaigns campaigns;

    @LocalServerPort
    int port;

    private Table table;
    private String campaign;

    @BeforeEach
    void aCampaign() throws Exception {
        table = campaigns.withAPlayer();
        campaign = "/api/v1/campaigns/" + table.id();
    }

    private String entry(String kind, String text) throws Exception {
        String found = table.dm()
                .get(campaign + "/catalogue?kinds=" + kind + "&text=" + text)
                .andReturn()
                .getResponse()
                .getContentAsString();
        return JsonPath.read(found, "$[0].id");
    }

    private String show(String entry) throws Exception {
        var body = Map.of("page", UUID.randomUUID(), "entry", entry, "readers", Stories.EVERYBODY);
        String answer = table.dm()
                .post(campaign + "/shown-entries", body)
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();
        return JsonPath.read(answer, "$.page");
    }

    @Test
    void aSpellGetsToThePlayersAndLeadsToItsSheet() throws Exception {
        var fireball = entry("SPELL", "fireball");
        try (var player = Device.of(table.player(), port).enter(table.id())) {
            var page = show(fireball);

            var heard = player.hears("PAGE");
            assertThat(heard.at("/page/cover/title").asString()).isEqualTo("Bola de fuego");
            assertThat(heard.at("/page/cover/entry").asString()).isEqualTo(fireball);
            assertThat(heard.get("isNew").asBoolean()).isTrue();

            // The next evening it is the same page, and they have it in front of them again.
            assertThat(show(fireball)).isEqualTo(page);
            assertThat(player.hears("PAGE").get("isNew").asBoolean()).isTrue();
        }
        table.player().get(campaign + "/story").andExpect(jsonPath("$.covers", hasSize(1)));
        table.player().get(campaign + "/catalogue/" + fireball).andExpect(status().isOk());
    }

    @Test
    void ofAMonsterThereIsNoWayToItsNumbers() throws Exception {
        var aboleth = entry("MONSTER", "aboleth");
        var page = show(aboleth);

        String seen = table.player()
                .get(campaign + "/pages/" + page)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.page.cover.kind").value("CREATURE"))
                .andExpect(jsonPath("$.page.cover.title").value("Aboleth"))
                .andExpect(jsonPath("$.page.cover.emblem.drawing").value("brain-tentacle"))
                .andReturn()
                .getResponse()
                .getContentAsString();
        assertThat(seen).doesNotContain(aboleth);
        table.player().get(campaign + "/catalogue/" + aboleth).andExpect(status().isNotFound());
    }

    @Test
    void onlyTheDmShowsThings() throws Exception {
        var body = Map.of("page", UUID.randomUUID(), "entry", entry("SPELL", "fireball"), "readers", Stories.EVERYBODY);
        table.player().post(campaign + "/shown-entries", body).andExpect(status().isForbidden());

        var elvira = Stories.addPage(table.dm(), table.id(), "PERSON", "Elvira");
        var sheet = Map.of("monster", entry("MONSTER", "assassin"));
        table.player().put(Stories.page(table.id(), elvira) + "/sheet", sheet).andExpect(status().isForbidden());
        table.dm().put(Stories.page(table.id(), elvira) + "/readers", Stories.EVERYBODY);
        table.dm().put(Stories.page(table.id(), elvira) + "/sheet", sheet).andExpect(status().isNoContent());
        table.dm()
                .get(Stories.page(table.id(), elvira))
                .andExpect(jsonPath("$.page.cover.entry").exists());
        table.player()
                .get(Stories.page(table.id(), elvira))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.page.cover.entry").doesNotExist());
        table.dm()
                .post(
                        campaign + "/pages",
                        Map.of("id", UUID.randomUUID(), "kind", "CREATURE", "title", "Un monstruo de la nada"))
                .andExpect(status().isUnprocessableContent());
    }
}
