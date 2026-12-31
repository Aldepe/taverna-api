package io.github.aldepe.taverna.archive.infrastructure.persistence;

import io.github.aldepe.taverna.archive.application.TrashRepositoryPort;
import io.github.aldepe.taverna.archive.domain.Discarded;
import io.github.aldepe.taverna.archive.domain.Parcel;
import io.github.aldepe.taverna.archive.domain.Parcel.Link;
import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.shared.Deletable;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

@Repository
class PostgresTrash implements TrashRepositoryPort {

    private static final String ADD = """
            insert into trash (id, kind, name, campaign_id, owner_id, deleted_by, deleted_at, rows, links)
            values (:id, :kind, :name, :campaign, :owner, :by, :at, cast(:rows as jsonb), cast(:links as jsonb))
            on conflict (id) do update
                set name = excluded.name, deleted_by = excluded.deleted_by, deleted_at = excluded.deleted_at,
                    rows = excluded.rows, links = excluded.links
            """;

    /** Without what is inside, which can be a whole campaign. */
    private static final String FIND =
            "select id, kind, name, campaign_id, owner_id, deleted_by, deleted_at from trash where ";

    private final JdbcClient database;
    private final JsonMapper mapper;

    PostgresTrash(JdbcClient database, JsonMapper mapper) {
        this.database = database;
        this.mapper = mapper;
    }

    @Override
    public void add(Discarded what, Parcel parcel) {
        database.sql(ADD)
                .param("id", what.id())
                .param("kind", what.kind().name())
                .param("name", what.name())
                .param("campaign", what.campaign().map(CampaignId::value).orElse(null), Types.OTHER)
                .param("owner", what.owner().map(AccountId::value).orElse(null), Types.OTHER)
                .param("by", what.by().map(AccountId::value).orElse(null), Types.OTHER)
                .param("at", what.at().atOffset(ZoneOffset.UTC))
                .param("rows", rowsAsJson(parcel))
                .param("links", mapper.writeValueAsString(parcel.links()))
                .update();
    }

    /** They are already JSON, so it is only a matter of putting them together. */
    private String rowsAsJson(Parcel parcel) {
        var all = new StringBuilder("{");
        parcel.rows()
                .forEach((table, rows) -> all.append(all.length() > 1 ? "," : "")
                        .append(mapper.writeValueAsString(table))
                        .append(":[")
                        .append(String.join(",", rows))
                        .append(']'));
        return all.append('}').toString();
    }

    @Override
    public Optional<Discarded> hold(UUID id) {
        return database.sql(FIND + "id = :id for update")
                .param("id", id)
                .query((row, number) -> toDiscarded(row))
                .optional();
    }

    @Override
    public Parcel parcelOf(UUID id) {
        return database.sql("select rows::text as rows, links::text as links from trash where id = :id")
                .param("id", id)
                .query((row, number) -> toParcel(row.getString("rows"), row.getString("links")))
                .single();
    }

    private Parcel toParcel(String rows, String links) {
        var tables = new LinkedHashMap<String, List<String>>();
        mapper.readTree(rows)
                .properties()
                .forEach(table -> tables.put(
                        table.getKey(),
                        table.getValue().valueStream().map(JsonNode::toString).toList()));
        return new Parcel(tables, List.of(mapper.readValue(links, Link[].class)));
    }

    @Override
    public List<Discarded> in(CampaignId campaign) {
        return database.sql(FIND + "campaign_id = :campaign order by deleted_at desc, id")
                .param("campaign", campaign.value())
                .query((row, number) -> toDiscarded(row))
                .list();
    }

    @Override
    public List<Discarded> of(AccountId owner) {
        return database.sql(FIND + "owner_id = :owner order by deleted_at desc, id")
                .param("owner", owner.value())
                .query((row, number) -> toDiscarded(row))
                .list();
    }

    @Override
    public List<Discarded> before(Instant when) {
        return database.sql(FIND + "deleted_at < :when order by deleted_at for update skip locked")
                .param("when", when.atOffset(ZoneOffset.UTC))
                .query((row, number) -> toDiscarded(row))
                .list();
    }

    @Override
    public void delete(UUID id) {
        database.sql("delete from trash where id = :id").param("id", id).update();
    }

    private static Discarded toDiscarded(ResultSet row) throws SQLException {
        return new Discarded(
                row.getObject("id", UUID.class),
                Deletable.valueOf(row.getString("kind")),
                row.getString("name"),
                idIn(row, "campaign_id").map(CampaignId::new),
                idIn(row, "owner_id").map(AccountId::new),
                idIn(row, "deleted_by").map(AccountId::new),
                row.getObject("deleted_at", OffsetDateTime.class).toInstant());
    }

    private static Optional<UUID> idIn(ResultSet row, String column) throws SQLException {
        return Optional.ofNullable(row.getObject(column, UUID.class));
    }
}
