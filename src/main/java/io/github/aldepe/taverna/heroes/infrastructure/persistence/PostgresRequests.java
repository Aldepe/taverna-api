package io.github.aldepe.taverna.heroes.infrastructure.persistence;

import io.github.aldepe.taverna.heroes.application.RequestRepositoryPort;
import io.github.aldepe.taverna.heroes.domain.Request;
import io.github.aldepe.taverna.heroes.domain.Request.Asked;
import io.github.aldepe.taverna.heroes.domain.Request.Damage;
import io.github.aldepe.taverna.heroes.domain.Request.Result;
import io.github.aldepe.taverna.rulebook.RollKind;
import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.shared.CreatureId;
import io.github.aldepe.taverna.shared.RollId;
import io.github.aldepe.taverna.shared.TokenId;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import tools.jackson.databind.json.JsonMapper;

@Repository
class PostgresRequests implements RequestRepositoryPort {

    private final JdbcClient database;
    private final JsonMapper mapper;

    PostgresRequests(JdbcClient database, JsonMapper mapper) {
        this.database = database;
        this.mapper = mapper;
    }

    /** Everything but what is asked for by its column. */
    record RequestRow(
            RollKind kind,
            String key,
            String label,
            Integer difficulty,
            boolean blind,
            DamageRow damage,
            List<AskedRow> asked) {}

    record DamageRow(UUID roll, int amount, String type, boolean half) {}

    record AskedRow(UUID creature, UUID token, UUID owner, String name, ResultRow result) {}

    record ResultRow(UUID roll, int total, int natural) {}

    @Override
    public Optional<Request> find(CampaignId campaign, UUID id) {
        return database.sql("select * from roll_request where campaign_id = :campaign and id = :id")
                .param("campaign", campaign.value())
                .param("id", id)
                .query((row, number) -> toRequest(row))
                .optional();
    }

    @Override
    public List<Request> in(CampaignId campaign) {
        return database.sql("select * from roll_request where campaign_id = :campaign order by asked_at desc, id")
                .param("campaign", campaign.value())
                .query((row, number) -> toRequest(row))
                .list();
    }

    @Override
    public void save(Request request) {
        database.sql("""
                        insert into roll_request (id, campaign_id, request, asked_at)
                        values (:id, :campaign, cast(:request as jsonb), :at)
                        on conflict (id) do update set request = excluded.request
                        """)
                .param("id", request.id())
                .param("campaign", request.campaign().value())
                .param("request", mapper.writeValueAsString(toRow(request)))
                .param("at", request.at().atOffset(ZoneOffset.UTC))
                .update();
    }

    @Override
    public void delete(UUID id) {
        database.sql("delete from roll_request where id = :id").param("id", id).update();
    }

    private static RequestRow toRow(Request request) {
        return new RequestRow(
                request.kind(),
                request.key(),
                request.label(),
                request.difficulty().orElse(null),
                request.blind(),
                request.damage()
                        .map(it -> new DamageRow(
                                it.roll().map(RollId::value).orElse(null), it.amount(), it.type(), it.half()))
                        .orElse(null),
                request.asked().stream()
                        .map(it -> new AskedRow(
                                it.creature().value(),
                                it.token().map(TokenId::value).orElse(null),
                                it.owner().map(AccountId::value).orElse(null),
                                it.name(),
                                it.result()
                                        .map(result -> new ResultRow(
                                                result.roll().map(RollId::value).orElse(null),
                                                result.total(),
                                                result.natural()))
                                        .orElse(null)))
                        .toList());
    }

    private Request toRequest(ResultSet row) throws SQLException {
        var it = mapper.readValue(row.getString("request"), RequestRow.class);
        return new Request(
                row.getObject("id", UUID.class),
                new CampaignId(row.getObject("campaign_id", UUID.class)),
                it.kind(),
                it.key(),
                it.label(),
                Optional.ofNullable(it.difficulty()),
                it.blind(),
                Optional.ofNullable(it.damage())
                        .map(damage -> new Damage(
                                Optional.ofNullable(damage.roll()).map(RollId::new),
                                damage.amount(),
                                damage.type(),
                                damage.half())),
                it.asked().stream().map(PostgresRequests::toAsked).toList(),
                row.getObject("asked_at", OffsetDateTime.class).toInstant());
    }

    private static Asked toAsked(AskedRow it) {
        return new Asked(
                new CreatureId(it.creature()),
                Optional.ofNullable(it.token()).map(TokenId::new),
                Optional.ofNullable(it.owner()).map(AccountId::new),
                it.name(),
                Optional.ofNullable(it.result())
                        .map(result -> new Result(
                                Optional.ofNullable(result.roll()).map(RollId::new),
                                result.total(),
                                result.natural())));
    }
}
