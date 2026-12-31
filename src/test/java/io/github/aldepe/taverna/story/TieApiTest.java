package io.github.aldepe.taverna.story;

import static io.github.aldepe.taverna.story.Stories.EVERYBODY;
import static io.github.aldepe.taverna.story.Stories.NOBODY;
import static io.github.aldepe.taverna.story.Stories.addPage;
import static io.github.aldepe.taverna.story.Stories.address;
import static io.github.aldepe.taverna.story.Stories.page;
import static io.github.aldepe.taverna.story.Stories.show;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import io.github.aldepe.taverna.Browser;
import io.github.aldepe.taverna.Campaigns;
import io.github.aldepe.taverna.Campaigns.Table;
import io.github.aldepe.taverna.IntegrationTest;
import io.github.aldepe.taverna.live.Device;
import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.shared.CreatureId;
import io.github.aldepe.taverna.tabletop.Figures;
import io.github.aldepe.taverna.tabletop.Figures.Appearance;
import io.github.aldepe.taverna.tabletop.Figures.Numbers;
import io.github.aldepe.taverna.tabletop.Figures.Update;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.support.TransactionTemplate;

/** Two people and the character of a player, and what they have to do with each other. */
@IntegrationTest
class TieApiTest {

    @Autowired
    Campaigns campaigns;

    @Autowired
    Figures figures;

    @Autowired
    TransactionTemplate transaction;

    @LocalServerPort
    int port;

    private Table table;
    private Browser dm;
    private Browser player;
    private UUID brais;
    private UUID elvira;
    private UUID aldric;

    @BeforeEach
    void somePeople() throws Exception {
        table = campaigns.withAPlayer();
        dm = table.dm();
        player = table.player();
        brais = addPage(dm, table.id(), "PERSON", "Brais");
        elvira = addPage(dm, table.id(), "PERSON", "Elvira, la farera");
        aldric = character("Sir Aldric", table.player().id);
        show(dm, table.id(), brais, EVERYBODY);
    }

    private UUID character(String name, AccountId owner) {
        var id = UUID.randomUUID();
        var look = new Appearance(name, Optional.empty(), Optional.empty(), 1);
        transaction.executeWithoutResult(status -> figures.write(
                new CampaignId(UUID.fromString(table.id())),
                table.dm().id,
                new CreatureId(id),
                Optional.of(owner),
                new Update(look, new Numbers(10, 15, 0, "9 m", 0))));
        return id;
    }

    private String ties() {
        return address(table.id()) + "/ties";
    }

    private static Map<String, Object> at(String what, UUID id) {
        return Map.of(what, id);
    }

    private ResultActions tie(
            Browser who,
            UUID id,
            Map<String, Object> from,
            Map<String, Object> to,
            String words,
            Map<String, Object> readers)
            throws Exception {
        return who.post(
                ties(),
                Map.of(
                        "id",
                        id,
                        "from",
                        from,
                        "to",
                        to,
                        "kind",
                        "FAMILY",
                        "words",
                        words,
                        "back",
                        "es hija de",
                        "readers",
                        readers));
    }

    @Test
    void aSecretBetweenTwoPeopleIsNotEvenHeard() throws Exception {
        var id = UUID.randomUUID();
        try (var listening = Device.of(player, port).enter(table.id())) {
            tie(dm, id, at("page", brais), at("page", elvira), "es el padre de", NOBODY)
                    .andExpect(status().isNoContent());
            dm.get(ties())
                    .andExpect(jsonPath("$.ties", hasSize(1)))
                    .andExpect(jsonPath("$.ties[0].from.page").value(brais.toString()))
                    .andExpect(jsonPath("$.ties[0].to.page").value(elvira.toString()))
                    .andExpect(jsonPath("$.ties[0].back").value("es hija de"))
                    .andExpect(jsonPath("$.ties[0].backstage.version").value(0));
            player.get(ties()).andExpect(jsonPath("$.ties", hasSize(0)));

            dm.put(ties() + "/" + id, writing("es el padre de", EVERYBODY, 0)).andExpect(status().isNoContent());
            player.get(ties()).andExpect(jsonPath("$.ties", hasSize(0)));
            show(dm, table.id(), elvira, EVERYBODY);
            assertThat(listening.hears("PAGE").at("/page/cover/id").asString()).isEqualTo(elvira.toString());
            assertThat(listening.everything()).doesNotContain(id.toString()).doesNotContain("padre");

            player.get(ties())
                    .andExpect(jsonPath("$.ties", hasSize(1)))
                    .andExpect(jsonPath("$.ties[0].words").value("es el padre de"))
                    .andExpect(jsonPath("$.ties[0].backstage").doesNotExist());
            dm.put(ties() + "/" + id, writing("la busca", EVERYBODY, 1)).andExpect(status().isNoContent());
            assertThat(listening.hears("TIE").at("/tie/words").asString()).isEqualTo("la busca");
            dm.put(ties() + "/" + id, writing("la busca", NOBODY, 1))
                    .andExpect(status().isConflict())
                    .andExpect(jsonPath("$.reason").value("TIE_CHANGED"));
            dm.delete(ties() + "/" + id).andExpect(status().isNoContent());
            assertThat(listening.hears("TIE_GONE").get("tie").asString()).isEqualTo(id.toString());
        }
    }

    private static Map<String, Object> writing(String words, Map<String, Object> readers, int version) {
        return Map.of("kind", "FAMILY", "words", words, "back", "", "readers", readers, "version", version);
    }

    @Test
    void aPlayerWritesAboutTheirCharacterAndNobodyElse() throws Exception {
        var other = campaigns.join(table.id(), "Lucía");
        var id = UUID.randomUUID();
        tie(player, id, at("character", aldric), at("page", brais), "le debe dinero a", NOBODY)
                .andExpect(status().isNoContent());

        player.get(ties())
                .andExpect(jsonPath("$.ties[0].from.character").value(aldric.toString()))
                .andExpect(jsonPath("$.ties[0].aside").value(true))
                .andExpect(jsonPath("$.ties[0].backstage.readers.everybody").value(false));
        dm.get(ties()).andExpect(jsonPath("$.ties", hasSize(1)));
        other.get(ties()).andExpect(jsonPath("$.ties", hasSize(0)));

        tie(other, UUID.randomUUID(), at("character", aldric), at("page", brais), "le odia", EVERYBODY)
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.reason").value("NOT_YOUR_TIE"));
        other.delete(ties() + "/" + id)
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.reason").value("TIE_NOT_FOUND"));
        tie(player, UUID.randomUUID(), at("character", aldric), at("page", elvira), "la conoce", EVERYBODY)
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.reason").value("PAGE_NOT_FOUND"));
        tie(player, UUID.randomUUID(), Map.of(), at("page", brais), "nadie", EVERYBODY)
                .andExpect(jsonPath("$.reason").value("TIE_NOT_VALID"));

        var stranger = campaigns.withAPlayer();
        stranger.dm().get(ties()).andExpect(status().isNotFound());
        stranger.dm()
                .delete(address(stranger.id()) + "/ties/" + id)
                .andExpect(jsonPath("$.reason").value("TIE_NOT_FOUND"));
        stranger.dm()
                .post(
                        address(stranger.id()) + "/ties",
                        Map.of(
                                "id",
                                UUID.randomUUID(),
                                "from",
                                at("character", aldric),
                                "to",
                                at("page", brais),
                                "kind",
                                "STORY",
                                "words",
                                "se cuela en",
                                "back",
                                "",
                                "readers",
                                EVERYBODY))
                .andExpect(status().isNotFound());
    }

    @Test
    void whatIsDeletedTakesItsTiesWithIt() throws Exception {
        tie(dm, UUID.randomUUID(), at("page", brais), at("page", elvira), "es el padre de", NOBODY);
        tie(dm, UUID.randomUUID(), at("character", aldric), at("page", brais), "le debe dinero a", NOBODY);

        dm.delete(page(table.id(), elvira)).andExpect(status().isNoContent());
        dm.get(ties()).andExpect(jsonPath("$.ties", hasSize(1)));
        dm.delete(address(table.id()) + "/characters/" + aldric).andExpect(status().isNoContent());
        dm.get(ties()).andExpect(jsonPath("$.ties", hasSize(0)));
    }

    @Test
    void whoLeavesDoesNotSeeAnythingIfTheyComeBack() throws Exception {
        var other = campaigns.join(table.id(), "Lucía");
        var some = Map.<String, Object>of("everybody", false, "players", List.of(other.id.value()));
        tie(dm, UUID.randomUUID(), at("page", brais), at("character", aldric), "vigila a", some);
        other.get(ties()).andExpect(jsonPath("$.ties", hasSize(1)));

        dm.delete(address(table.id()) + "/players/" + other.id.value()).andExpect(status().isNoContent());

        dm.get(ties()).andExpect(jsonPath("$.ties[0].backstage.readers.players", hasSize(0)));
    }
}
