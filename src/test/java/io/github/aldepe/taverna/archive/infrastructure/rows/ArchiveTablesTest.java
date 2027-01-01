package io.github.aldepe.taverna.archive.infrastructure.rows;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.aldepe.taverna.IntegrationTest;
import io.github.aldepe.taverna.archive.WholeCampaigns;
import io.github.aldepe.taverna.archive.infrastructure.rows.RowStore.Rows;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;
import tools.jackson.databind.json.JsonMapper;

/** That nobody forgets the trash and the saved campaigns when there is a new table. */
@IntegrationTest
class ArchiveTablesTest {

    /** These ones are not of a campaign: of the server, of an account or of the catalogue. Everything else has to be. */
    private static final Set<String> OF_NO_CAMPAIGN = Set.of(
            "flyway_schema_history",
            "server_start",
            "pulse",
            "failure",
            "logbook",
            "account",
            "account_book",
            "dice_set",
            "email_link",
            "spring_session",
            "spring_session_attributes",
            "entry",
            "catalogue_source",
            "archive_seal");

    /** And these are, but they stay behind: the trash, and the secret of the invitation. */
    private static final Set<String> LEFT_BEHIND = Set.of("trash", "campaign_invitation");

    @Autowired
    WholeCampaigns campaigns;

    @Autowired
    JdbcClient database;

    @Autowired
    JsonMapper mapper;

    private RowStore store;

    @BeforeEach
    void theTables() {
        store = new RowStore(database, mapper);
    }

    @Test
    void theTestCampaignHasSomethingInEachTableThatACampaignCanHave() throws Exception {
        var whole = campaigns.create();
        var rows = new Rows();
        store.collect(rows, "campaign", List.of(whole.id()), LEFT_BEHIND);

        var expected = store.tables().byName().keySet().stream()
                .filter(name -> !OF_NO_CAMPAIGN.contains(name) && !LEFT_BEHIND.contains(name))
                .toList();
        assertThat(rows.tables())
                .as("a table that is not here has to be in WholeCampaigns, or in one of the lists of this test")
                .containsExactlyInAnyOrderElementsOf(expected);
        assertThat(expected)
                .allSatisfy(name -> assertThat(rows.of(name)).as(name).isNotEmpty());
    }

    @Test
    void theOnesThatOthersPointToGoFirst() {
        var ordered = store.tables().inOrder(store.tables().byName().keySet());

        assertThat(ordered).hasSameSizeAs(store.tables().byName().keySet());
        for (var table : store.tables().byName().values()) {
            for (var way : table.ways()) {
                if (!way.to().equals(table.name())) {
                    assertThat(ordered.indexOf(way.to()))
                            .as("%s before %s", way.to(), table.name())
                            .isLessThan(ordered.indexOf(table.name()));
                }
            }
        }
    }

    @Test
    void whatTheDatabaseFillsInByItselfIsNotWritten() {
        assertThat(store.tables().table("page").leftOut()).containsExactly("words", "players_words");
        assertThat(store.tables().table("page").written()).contains("title").doesNotContain("words");
        assertThat(store.tables().table("world_route").ways())
                .filteredOn(way -> way.to().equals("world_pin"))
                .extracting(Tables.Way::columns)
                .containsExactlyInAnyOrder(List.of("map_id", "from_id"), List.of("map_id", "to_id"));
    }
}
