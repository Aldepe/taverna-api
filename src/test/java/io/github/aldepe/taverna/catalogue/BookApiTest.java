package io.github.aldepe.taverna.catalogue;

import static java.util.concurrent.TimeUnit.SECONDS;
import static org.awaitility.Awaitility.await;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import io.github.aldepe.taverna.Campaigns;
import io.github.aldepe.taverna.Campaigns.Table;
import io.github.aldepe.taverna.IntegrationTest;
import io.github.aldepe.taverna.People;
import io.github.aldepe.taverna.catalogue.application.KeepUpToDate;
import io.github.aldepe.taverna.catalogue.domain.Entry;
import io.github.aldepe.taverna.catalogue.domain.EntrySource;
import io.github.aldepe.taverna.catalogue.domain.Origin.EntryLanguage;
import io.github.aldepe.taverna.catalogue.domain.Origin.Published;
import io.github.aldepe.taverna.catalogue.domain.SourceId;
import io.github.aldepe.taverna.catalogue.domain.Spell;
import io.github.aldepe.taverna.catalogue.domain.SpellSchool;
import io.github.aldepe.taverna.rulebook.CharacterClass;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

/** Nobody answers for the books during the tests, so what is in one of them is written here. */
@IntegrationTest
class BookApiTest {

    private static final SourceId BOOK = new SourceId(EntrySource.OPEN5E, "kp");

    @Autowired
    Campaigns campaigns;

    @Autowired
    People people;

    @Autowired
    KeepUpToDate keep;

    private Table table;
    private String books;

    @BeforeEach
    void aCampaign() throws Exception {
        table = campaigns.withAPlayer();
        books = "/api/v1/campaigns/" + table.id() + "/catalogue/books";
    }

    private static Entry spell(String id, String name) {
        var origin = new Published(
                BOOK,
                id,
                Set.of(id),
                "2014",
                "Kobold Press Compilation",
                EntryLanguage.ENGLISH,
                "OGL-1.0a",
                Optional.empty(),
                Instant.now());
        return Entry.published(
                name,
                name,
                origin,
                new Spell(
                        1,
                        SpellSchool.ILLUSION,
                        List.of(CharacterClass.BARD),
                        "Action",
                        "Self",
                        "V",
                        "1 minute",
                        false,
                        false,
                        "It is only here for the tests.",
                        Optional.empty()));
    }

    /** As if somebody had already brought it. */
    private void theBookIsHere() {
        if (!keep.hasEdition(BOOK, "")) {
            keep.begin(BOOK);
            keep.keep(List.of(spell("kp_tall-tale", "Tall Tale")));
            keep.done(BOOK, "", 1);
        }
    }

    private String look(String question) {
        return "/api/v1/campaigns/" + table.id() + "/catalogue?kinds=SPELL&" + question;
    }

    @Test
    void theDmChoosesTheBooksOfAllOfTheirCampaigns() throws Exception {
        theBookIsHere();
        table.dm()
                .get(books)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(18)))
                .andExpect(jsonPath("$[?(@.chosen == true)]", hasSize(0)))
                .andExpect(jsonPath("$[?(@.id == 'kp')].title", contains("Kobold Press Compilation")))
                .andExpect(jsonPath("$[?(@.id == 'kp')].licences[0]", contains("OGL-1.0a")))
                .andExpect(jsonPath("$[?(@.id == 'kp')].here", contains(1)))
                .andExpect(jsonPath("$[?(@.id == 'kp')].contents[0].kind", contains("SPELL")));
        // Until then, nobody finds what is in it.
        table.player().get(look("text=tall")).andExpect(jsonPath("$", hasSize(0)));

        table.dm().put(books + "/kp", Map.of()).andExpect(status().isAccepted());

        table.dm().get(books).andExpect(jsonPath("$[?(@.chosen == true)].id", contains("kp")));
        table.player()
                .get(look("text=tall"))
                .andExpect(jsonPath("$[*].name", contains("Tall Tale")))
                .andExpect(jsonPath("$[0].inEnglish").value(true))
                .andExpect(jsonPath("$[0].ruleset").value("2014"));
        table.player().get(look("ruleset=2024")).andExpect(jsonPath("$[*].name", not(hasItem("Tall Tale"))));
        // A player only sees the ones that are used, to know who has written them.
        table.player().get(books).andExpect(jsonPath("$[*].id", contains("kp")));

        table.dm().delete(books + "/kp").andExpect(status().isNoContent());
        table.player().get(look("text=tall")).andExpect(jsonPath("$", hasSize(0)));
        table.player().get(books).andExpect(jsonPath("$", hasSize(0)));
    }

    @Test
    void theBooksOfADmAreNotTheOnesOfAnother() throws Exception {
        theBookIsHere();
        table.dm().put(books + "/kp", Map.of()).andExpect(status().isAccepted());
        var other = campaigns.withAPlayer();

        other.dm()
                .get("/api/v1/campaigns/" + other.id() + "/catalogue/books")
                .andExpect(jsonPath("$[?(@.chosen == true)]", hasSize(0)));
        other.player()
                .get("/api/v1/campaigns/" + other.id() + "/catalogue?kinds=SPELL&text=tall")
                .andExpect(jsonPath("$", hasSize(0)));
    }

    @Test
    void onlyTheDmChooses() throws Exception {
        table.player().put(books + "/kp", Map.of()).andExpect(status().isForbidden());
        table.player().delete(books + "/kp").andExpect(status().isForbidden());
        var stranger = people.signedIn("Oier");
        stranger.get(books).andExpect(status().isNotFound());
        stranger.put(books + "/kp", Map.of()).andExpect(status().isNotFound());
        people.browser().get(books).andExpect(status().isUnauthorized());
        table.dm()
                .put(books + "/a-book-that-nobody-has-opened", Map.of())
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.reason").value("BOOK_NOT_FOUND"));
    }

    @Test
    void whenNobodyAnswersItSaysSoAndTheBookIsStillChosen() throws Exception {
        table.dm().put(books + "/wz", Map.of()).andExpect(status().isAccepted());

        await().atMost(20, SECONDS)
                .untilAsserted(() -> table.dm()
                        .get(books)
                        .andExpect(jsonPath("$[?(@.id == 'wz')].state", contains("FAILED")))
                        .andExpect(jsonPath("$[?(@.id == 'wz')].trouble", contains("UNREACHABLE")))
                        .andExpect(jsonPath("$[?(@.id == 'wz')].chosen", contains(true))));
        // Right after, it would not work either.
        table.dm()
                .put(books + "/wz", Map.of())
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.reason").value("ALREADY_UPDATING"));
    }
}
