package io.github.aldepe.taverna.story.infrastructure.persistence;

import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.shared.CreatureId;
import io.github.aldepe.taverna.shared.PageId;
import io.github.aldepe.taverna.story.application.TieRepositoryPort;
import io.github.aldepe.taverna.story.domain.Readers;
import io.github.aldepe.taverna.story.domain.Tie;
import io.github.aldepe.taverna.story.domain.TieEnd;
import io.github.aldepe.taverna.story.domain.TieEnd.AtCharacter;
import io.github.aldepe.taverna.story.domain.TieEnd.AtPage;
import io.github.aldepe.taverna.story.domain.TieId;
import io.github.aldepe.taverna.story.domain.TieKind;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class PostgresTies implements TieRepositoryPort {

    private static final String WITH_ITS_READERS = """
            select t.*, array(select account_id from tie_reader where tie_id = t.id) as readers from tie t
            """;

    private final JdbcClient database;

    PostgresTies(JdbcClient database) {
        this.database = database;
    }

    @Override
    public Optional<Tie> find(CampaignId campaign, TieId id) {
        return database.sql(WITH_ITS_READERS + "where campaign_id = :campaign and id = :id")
                .param("campaign", campaign.value())
                .param("id", id.value())
                .query((row, number) -> toTie(row))
                .optional();
    }

    @Override
    public List<Tie> in(CampaignId campaign) {
        return database.sql(WITH_ITS_READERS + "where campaign_id = :campaign order by written_at, id")
                .param("campaign", campaign.value())
                .query((row, number) -> toTie(row))
                .list();
    }

    @Override
    public int count(CampaignId campaign, AccountId author) {
        return database.sql("select count(*) from tie where campaign_id = :campaign and author_id = :author")
                .param("campaign", campaign.value())
                .param("author", author.value())
                .query(Integer.class)
                .single();
    }

    @Override
    public void add(Tie tie) {
        write(tie, """
                insert into tie (id, campaign_id, from_page_id, from_creature_id, to_page_id, to_creature_id, kind, words,
                                 back, author_id, shown_to_all, shown_at, written_at, version)
                values (:id, :campaign, :fromPage, :fromCharacter, :toPage, :toCharacter, :kind, :words,
                        :back, :author, :everybody, :since, clock_timestamp(), :version)
                """);
        show(tie);
    }

    @Override
    public void save(Tie tie) {
        write(tie, """
                update tie set kind = :kind, words = :words, back = :back, shown_to_all = :everybody,
                               shown_at = :since, version = :version
                where id = :id
                """);
        database.sql("delete from tie_reader where tie_id = :id")
                .param("id", tie.id().value())
                .update();
        show(tie);
    }

    private void write(Tie tie, String sql) {
        database.sql(sql)
                .param("id", tie.id().value())
                .param("campaign", tie.campaign().value())
                .param("fromPage", tie.from().aPage().map(PageId::value).orElse(null))
                .param(
                        "fromCharacter",
                        tie.from().aCharacter().map(CreatureId::value).orElse(null))
                .param("toPage", tie.to().aPage().map(PageId::value).orElse(null))
                .param(
                        "toCharacter",
                        tie.to().aCharacter().map(CreatureId::value).orElse(null))
                .param("kind", tie.kind().name())
                .param("words", tie.words())
                .param("back", tie.back())
                .param("author", tie.author().map(AccountId::value).orElse(null))
                .param("everybody", tie.readers().everybody())
                .param(
                        "since",
                        tie.readers()
                                .since()
                                .map(it -> it.atOffset(ZoneOffset.UTC))
                                .orElse(null))
                .param("version", tie.version())
                .update();
    }

    private void show(Tie tie) {
        tie.readers()
                .some()
                .forEach(reader -> database.sql("insert into tie_reader (tie_id, account_id) values (:id, :reader)")
                        .param("id", tie.id().value())
                        .param("reader", reader.value())
                        .update());
    }

    @Override
    public void delete(TieId id) {
        database.sql("delete from tie where id = :id").param("id", id.value()).update();
    }

    @Override
    public void forget(CampaignId campaign, AccountId reader) {
        database.sql("""
                        delete from tie_reader using tie
                        where tie.id = tie_reader.tie_id and tie.campaign_id = :campaign
                          and tie_reader.account_id = :reader
                        """)
                .param("campaign", campaign.value())
                .param("reader", reader.value())
                .update();
    }

    private static Tie toTie(ResultSet row) throws SQLException {
        var since = Optional.ofNullable(row.getObject("shown_at", OffsetDateTime.class))
                .map(OffsetDateTime::toInstant);
        var some = Stream.of((UUID[]) row.getArray("readers").getArray())
                .map(AccountId::new)
                .collect(Collectors.toSet());
        return new Tie(
                new TieId(row.getObject("id", UUID.class)),
                new CampaignId(row.getObject("campaign_id", UUID.class)),
                endIn(row, "from"),
                endIn(row, "to"),
                TieKind.valueOf(row.getString("kind")),
                row.getString("words"),
                row.getString("back"),
                Optional.ofNullable(row.getObject("author_id", UUID.class)).map(AccountId::new),
                new Readers(row.getBoolean("shown_to_all"), some, since),
                row.getInt("version"));
    }

    private static TieEnd endIn(ResultSet row, String side) throws SQLException {
        var page = row.getObject(side + "_page_id", UUID.class);
        return page == null
                ? new AtCharacter(new CreatureId(row.getObject(side + "_creature_id", UUID.class)))
                : new AtPage(new PageId(page));
    }
}
