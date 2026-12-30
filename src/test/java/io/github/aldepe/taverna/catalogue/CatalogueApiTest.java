package io.github.aldepe.taverna.catalogue;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.everyItem;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasItems;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import io.github.aldepe.taverna.Campaigns;
import io.github.aldepe.taverna.Campaigns.Table;
import io.github.aldepe.taverna.IntegrationTest;
import io.github.aldepe.taverna.People;
import io.github.aldepe.taverna.People.Person;
import io.github.aldepe.taverna.images.Pictures;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.ResultActions;

@IntegrationTest
class CatalogueApiTest {

    private static final String EVERYTHING = "MONSTER,SPELL,EQUIPMENT,MAGIC_ITEM,RULE";

    @Autowired
    People people;

    @Autowired
    Campaigns campaigns;

    private Table table;
    private String campaign;

    @BeforeEach
    void aCampaign() throws Exception {
        table = campaigns.withAPlayer();
        campaign = "/api/v1/campaigns/" + table.id();
    }

    private ResultActions look(Person who, String question) throws Exception {
        return who.get(campaign + "/catalogue?" + question).andExpect(status().isOk());
    }

    private String idOf(Person who, String question) throws Exception {
        return JsonPath.read(look(who, question).andReturn().getResponse().getContentAsString(), "$[0].id");
    }

    @Test
    void theWholeDocumentIsHereFromTheStart() throws Exception {
        var howMany = Map.of("MONSTER", 337, "SPELL", 339, "EQUIPMENT", 157, "MAGIC_ITEM", 258, "RULE", 308);
        for (var kind : howMany.entrySet()) {
            look(table.dm(), "kinds=" + kind.getKey()).andExpect(jsonPath("$", hasSize(kind.getValue())));
        }
        table.dm()
                .get(campaign + "/catalogue/sources")
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].source").value("SRD"))
                .andExpect(jsonPath("$[0].state").value("DONE"))
                .andExpect(jsonPath("$[0].added").value(1447))
                .andExpect(jsonPath("$[1].source").value("SRD_2014"))
                .andExpect(jsonPath("$[1].added").value(8));
    }

    @Test
    void aMonsterIsFoundByItsNameInBothLanguagesAndWithoutItsAccents() throws Exception {
        look(table.dm(), "kinds=MONSTER&text=aguila")
                .andExpect(jsonPath("$[*].name", contains("Águila", "Águila gigante")));
        look(table.dm(), "kinds=MONSTER&text=owlbear").andExpect(jsonPath("$[*].name", contains("Oso lechuza")));
        // The ones that begin like that go first, and it finds them while somebody is still writing.
        look(table.dm(), "kinds=MONSTER&text=lob")
                .andExpect(jsonPath("$[0:3].name", hasItems("Lobo", "Lobo terrible")));
        look(table.dm(), "kinds=MONSTER&text=lob").andExpect(jsonPath("$[*].name", hasItem("Hombre lobo")));
        look(table.dm(), "kinds=MONSTER&text=lobos").andExpect(jsonPath("$[*].name", hasItem("Lobo")));
        look(table.dm(), "kinds=MAGIC_ITEM&text=bola")
                .andExpect(jsonPath("$[*].name", not(hasItem("Bolsa de trucos"))));
        look(table.dm(), "kinds=MONSTER&text=contemplador").andExpect(jsonPath("$", hasSize(0)));
        // Nothing that somebody writes is ever part of the question.
        look(table.dm(), "kinds=MONSTER&text=" + "':*  | ! x)%3B--").andExpect(jsonPath("$", hasSize(0)));
    }

    @Test
    void theDmChoosesByTypeAndByChallenge() throws Exception {
        look(table.dm(), "kinds=MONSTER&categories=UNDEAD&to=0.25")
                .andExpect(jsonPath("$[*].monster.type", everyItem(is("UNDEAD"))))
                .andExpect(jsonPath("$[*].name", hasItems("Esqueleto", "Zombi")))
                .andExpect(jsonPath("$[*].name", not(hasItem("Liche"))));
        look(table.dm(), "kinds=MONSTER&categories=DRAGON,GIANT&from=20")
                .andExpect(jsonPath("$[*].name", hasItem("Dragón rojo anciano")));
        look(table.dm(), "kinds=SPELL&from=3&to=3&forClass=WIZARD&text=bola")
                .andExpect(jsonPath("$[*].name", contains("Bola de fuego")));
        look(table.dm(), "kinds=MAGIC_ITEM&rarity=ARTIFACT")
                .andExpect(jsonPath("$[*].name", contains("Orbe Dragontino")));
    }

    @Test
    void aRuleIsAlsoFoundByWhatItSays() throws Exception {
        look(table.player(), "kinds=RULE&text=cobertura")
                .andExpect(jsonPath("$[0].name").value("Cobertura"));
        look(table.player(), "kinds=RULE&text=aguantar la respiración")
                .andExpect(jsonPath("$[*].name", hasItem("Asfixia")));
    }

    @Test
    void whatACharacterIsMadeOfIsForEverybody() throws Exception {
        look(table.player(), "kinds=CLASS")
                .andExpect(jsonPath("$", hasSize(12)))
                .andExpect(jsonPath("$[?(@.name == 'Paladín')].heroClass.die", contains(10)))
                .andExpect(jsonPath("$[?(@.name == 'Paladín')].ruleset", contains("2024")));
        look(table.player(), "kinds=SPECIES,BACKGROUND").andExpect(jsonPath("$", hasSize(15)));
        look(table.player(), "kinds=SPECIES&ruleset=2014")
                .andExpect(jsonPath("$[*].name", contains("Semielfo", "Semiorco")));
        look(table.player(), "kinds=FEAT&categories=ORIGIN").andExpect(jsonPath("$[*].name", hasItem("Alerta")));

        var paladin = idOf(table.player(), "kinds=CLASS&text=paladin");
        look(table.player(), "kinds=SUBCLASS&categories=" + paladin)
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].subclass.class").value(paladin));
        table.player()
                .get(campaign + "/catalogue/" + paladin)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.heroClass.multiclass.weapons", contains("MARTIAL")))
                .andExpect(jsonPath("$.heroClass.columns.channel", hasSize(20)))
                .andExpect(jsonPath("$.heroClass.subclassLevels", contains(3, 7, 15, 20)))
                .andExpect(jsonPath("$.heroClass.features[0].key").value("imponer-las-manos"))
                .andExpect(jsonPath("$.heroClass.features[0].changes[0].amount.perLevel")
                        .value(5))
                .andExpect(jsonPath("$.monster").doesNotExist());
    }

    @Test
    void theListsCanBeOnlyOfTheNewRulesAndInSpanish() throws Exception {
        look(table.player(), "kinds=SPELL&language=SPANISH&ruleset=2024").andExpect(jsonPath("$", hasSize(339)));
        look(table.player(), "kinds=SPELL&language=ENGLISH").andExpect(jsonPath("$", hasSize(0)));
        look(table.player(), "kinds=SPELL&ruleset=2014").andExpect(jsonPath("$", hasSize(0)));
    }

    @Test
    void aSheetHasEverythingAndSaysWhereItComesFrom() throws Exception {
        var id = idOf(table.dm(), "kinds=MONSTER&text=aboleth");

        table.dm()
                .get(campaign + "/catalogue/" + id)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.english").value("Aboleth"))
                .andExpect(jsonPath("$.published.source").value("SRD"))
                .andExpect(jsonPath("$.published.language").value("SPANISH"))
                .andExpect(jsonPath("$.published.licence").value("CC-BY-4.0"))
                .andExpect(jsonPath("$.published.page").value(283))
                .andExpect(jsonPath("$.own").doesNotExist())
                .andExpect(jsonPath("$.monster.armorClass").value(17))
                .andExpect(jsonPath("$.monster.hitPoints").value(150))
                .andExpect(jsonPath("$.monster.abilities.strength.score").value(21))
                .andExpect(jsonPath("$.monster.legendary.timesInLair").value(4))
                .andExpect(jsonPath("$.monster.legendaryActions[*].name", hasSize(2)))
                .andExpect(jsonPath("$.spell").doesNotExist());
    }

    @Test
    void forAPlayerThereIsNoBestiary() throws Exception {
        var monster = idOf(table.dm(), "kinds=MONSTER&text=aboleth");
        var spell = idOf(table.player(), "kinds=SPELL&text=bola de fuego");

        look(table.player(), "kinds=MONSTER").andExpect(jsonPath("$", hasSize(0)));
        look(table.player(), "kinds=" + EVERYTHING + "&text=lobo")
                .andExpect(jsonPath("$[*].kind", not(hasItem("MONSTER"))));
        // It does not even say that it is not for them.
        table.player()
                .get(campaign + "/catalogue/" + monster)
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.reason").value("ENTRY_NOT_FOUND"));
        table.player()
                .get(campaign + "/catalogue/" + spell)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.spell.level").value(3));
        table.player().get(campaign + "/catalogue/sources").andExpect(status().isForbidden());
        table.player().post(campaign + "/catalogue/updates", Map.of()).andExpect(status().isForbidden());

        var stranger = people.signedIn("Oier");
        stranger.get(campaign + "/catalogue?kinds=SPELL").andExpect(status().isNotFound());
        stranger.get(campaign + "/catalogue/" + spell).andExpect(status().isNotFound());
        people.browser().get(campaign + "/catalogue?kinds=SPELL").andExpect(status().isUnauthorized());
    }

    /** The sheet of a goblin, as the web gets it. */
    private Map<String, Object> goblin() throws Exception {
        var id = idOf(table.dm(), "kinds=MONSTER&text=goblin warrior");
        String sheet = table.dm()
                .get(campaign + "/catalogue/" + id)
                .andReturn()
                .getResponse()
                .getContentAsString();
        return new HashMap<>(Map.of("basedOn", id, "monster", JsonPath.<Map<String, Object>>read(sheet, "$.monster")));
    }

    private Map<String, Object> aCopyWith(UUID id, String name, Map<String, Object> changes) throws Exception {
        var copy = goblin();
        var monster = new HashMap<>(JsonPath.<Map<String, Object>>read(copy, "$.monster"));
        monster.putAll(changes);
        copy.put("monster", monster);
        copy.put("id", id);
        copy.put("name", name);
        return copy;
    }

    @Test
    void aVariantBelongsToItsAuthorAndTheOriginalStaysAsItWas() throws Exception {
        var id = UUID.randomUUID();
        var original = idOf(table.dm(), "kinds=MONSTER&text=goblin warrior");
        String before = table.dm()
                .get(campaign + "/catalogue/" + original)
                .andReturn()
                .getResponse()
                .getContentAsString();

        table.dm()
                .post(
                        campaign + "/monsters",
                        aCopyWith(id, "Goblin tuerto", Map.of("hitPoints", 14, "challenge", "1/2")))
                .andExpect(status().isNoContent());

        look(table.dm(), "kinds=MONSTER&text=tuerto")
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].own").value(true))
                .andExpect(jsonPath("$[0].monster.hitPoints").value(14));
        look(table.dm(), "kinds=MONSTER&own=true").andExpect(jsonPath("$[*].name", contains("Goblin tuerto")));
        table.dm()
                .get(campaign + "/catalogue/" + id)
                .andExpect(jsonPath("$.own.basedOn").value(original))
                .andExpect(jsonPath("$.published").doesNotExist());
        assertThat(table.dm()
                        .get(campaign + "/catalogue/" + original)
                        .andReturn()
                        .getResponse()
                        .getContentAsString())
                .isEqualTo(before);
        // It is in all the campaigns that this person directs, and in no other one.
        var another = "/api/v1/campaigns/" + campaigns.create(table.dm(), "Mil y una deudas");
        table.dm().get(another + "/catalogue/" + id).andExpect(status().isOk());
        table.player().get(campaign + "/catalogue/" + id).andExpect(status().isNotFound());
        var stranger = campaigns.withAPlayer();
        stranger.dm()
                .get("/api/v1/campaigns/" + stranger.id() + "/catalogue/" + id)
                .andExpect(status().isNotFound());
        stranger.dm()
                .get("/api/v1/campaigns/" + stranger.id() + "/catalogue?kinds=MONSTER&text=tuerto")
                .andExpect(jsonPath("$", hasSize(0)));
        stranger.dm()
                .delete("/api/v1/campaigns/" + stranger.id() + "/monsters/" + id)
                .andExpect(status().isNotFound());
    }

    @Test
    void whatIsPublishedIsNeverChanged() throws Exception {
        var original = idOf(table.dm(), "kinds=MONSTER&text=goblin warrior");
        var change = Map.of("name", "Otro", "monster", goblin().get("monster"), "version", 0);

        table.dm()
                .put(campaign + "/monsters/" + original, change)
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.reason").value("ENTRY_NOT_YOURS"));
        table.dm().delete(campaign + "/monsters/" + original).andExpect(status().isForbidden());
        table.dm()
                .post(campaign + "/monsters", aCopyWith(UUID.fromString(original), "Otro", Map.of()))
                .andExpect(status().isForbidden());
        table.dm().delete(campaign + "/monsters/" + original + "/face").andExpect(status().isForbidden());
    }

    @Test
    void nobodyUndoesWhatTheyHaveNotSeen() throws Exception {
        var id = UUID.randomUUID();
        var address = campaign + "/monsters/" + id;
        table.dm()
                .post(campaign + "/monsters", aCopyWith(id, "Goblin tuerto", Map.of()))
                .andExpect(status().isNoContent());
        // The answer got lost and the web sends it again.
        table.dm()
                .post(campaign + "/monsters", aCopyWith(id, "Goblin tuerto", Map.of()))
                .andExpect(status().isNoContent());

        var change = Map.of("name", "Goblin ciego", "monster", goblin().get("monster"), "version", 0);
        table.dm().put(address, change).andExpect(status().isNoContent());
        table.dm()
                .put(address, change)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.reason").value("ENTRY_CHANGED"));
        look(table.dm(), "kinds=MONSTER&own=true").andExpect(jsonPath("$[*].name", contains("Goblin ciego")));

        table.player().put(address, change).andExpect(status().isForbidden());
        table.dm().delete(address).andExpect(status().isNoContent());
        table.dm().get(campaign + "/catalogue/" + id).andExpect(status().isNotFound());
    }

    @Test
    void aMonsterThatDoesNotMakeSenseIsRefused() throws Exception {
        for (var wrong : List.<Map<String, Object>>of(
                Map.of("hitPoints", 0),
                Map.of("armorClass", -1),
                Map.of("challenge", "31"),
                Map.of("hitDice", "muchos"),
                Map.of("legendary", Map.of("times", 0, "timesInLair", 0)),
                Map.of("actions", List.of(Map.of("name", " ", "text", "x"))))) {
            table.dm()
                    .post(campaign + "/monsters", aCopyWith(UUID.randomUUID(), "Imposible", wrong))
                    .andExpect(status().isUnprocessableContent())
                    .andExpect(jsonPath("$.reason").value("ENTRY_NOT_VALID"));
        }
        for (var wrong : List.<Map<String, Object>>of(
                Map.of("type", "SMURF"),
                Map.of("sizes", List.of()),
                Map.of("emblem", Map.of("drawing", "../../etc/passwd", "enamel", "RED")))) {
            table.dm()
                    .post(campaign + "/monsters", aCopyWith(UUID.randomUUID(), "Imposible", wrong))
                    .andExpect(status().isBadRequest());
        }
        look(table.dm(), "kinds=MONSTER&own=true").andExpect(jsonPath("$", hasSize(0)));
    }

    @Test
    void theFaceOfAMonsterIsOnlyForItsAuthor() throws Exception {
        var id = UUID.randomUUID();
        var address = campaign + "/monsters/" + id;
        table.dm()
                .post(campaign + "/monsters", aCopyWith(id, "Goblin tuerto", Map.of()))
                .andExpect(status().isNoContent());

        String face = JsonPath.read(
                table.dm()
                        .upload(address + "/face", Map.of("image", Pictures.webp()), Map.of())
                        .andExpect(status().isCreated())
                        .andReturn()
                        .getResponse()
                        .getContentAsString(),
                "$.id");

        look(table.dm(), "kinds=MONSTER&own=true")
                .andExpect(jsonPath("$[0].monster.face").value(face));
        table.dm().get("/api/v1/images/" + face).andExpect(status().isOk());
        table.player().get("/api/v1/images/" + face).andExpect(status().isNotFound());
        // Another one takes its place, and the file of the first one goes away with it.
        table.dm()
                .upload(address + "/face", Map.of("image", Pictures.png(64, 64)), Map.of())
                .andExpect(status().isCreated());
        table.dm().get("/api/v1/images/" + face).andExpect(status().isNotFound());
        table.dm().delete(address + "/face").andExpect(status().isNoContent());
        look(table.dm(), "kinds=MONSTER&own=true")
                .andExpect(jsonPath("$[0].monster.face").doesNotExist())
                .andExpect(jsonPath("$[0].monster.emblem.drawing").value("goblin-head"));
    }

    @Test
    void withoutAPublicApiThereIsNobodyToAsk() throws Exception {
        table.dm()
                .post(campaign + "/catalogue/updates", Map.of())
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.reason").value("NOBODY_TO_ASK"));
    }
}
