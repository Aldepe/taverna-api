package io.github.aldepe.taverna.dice.infrastructure.persistence;

import io.github.aldepe.taverna.dice.application.RollRepositoryPort;
import io.github.aldepe.taverna.dice.domain.Against;
import io.github.aldepe.taverna.dice.domain.Aim;
import io.github.aldepe.taverna.dice.domain.Die;
import io.github.aldepe.taverna.dice.domain.Roll;
import io.github.aldepe.taverna.dice.domain.RolledPiece;
import io.github.aldepe.taverna.dice.domain.Tally;
import io.github.aldepe.taverna.rulebook.Ability;
import io.github.aldepe.taverna.rulebook.Edge;
import io.github.aldepe.taverna.rulebook.Formula;
import io.github.aldepe.taverna.rulebook.Outcome;
import io.github.aldepe.taverna.rulebook.Portion;
import io.github.aldepe.taverna.rulebook.RollKind;
import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.shared.CreatureId;
import io.github.aldepe.taverna.shared.Enamel;
import io.github.aldepe.taverna.shared.PageId;
import io.github.aldepe.taverna.shared.RollId;
import io.github.aldepe.taverna.shared.Secrecy;
import io.github.aldepe.taverna.shared.TokenId;
import io.github.aldepe.taverna.shared.Viewer;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

/** Each roll is written once and read as it was, so its dice are only a document. */
@Repository
class PostgresRolls implements RollRepositoryPort {

    private static final String ADD = """
            insert into roll (id, campaign_id, evening_id, account_id, creature_id, name, kind, key, label, pieces, total,
                              "natural", edge, secrecy, by_hand, enamel, aim_token_id, aim_name, outcome, portion,
                              save, difficulty, half, request_id, rolled_at)
            values (:id, :campaign, :evening, :account, :creature, :name, :kind, :key, :label, cast(:pieces as jsonb),
                    :total, :natural, :edge, :secrecy, :byHand, :enamel, :aimToken, :aimName, :outcome, :portion,
                    :save, :difficulty, :half, :request, :at)
            """;

    /** The same rule as in the domain, so that a page of them is always full. */
    private static final String LAST = """
            select * from roll
            where campaign_id = :campaign and rolled_at < :before
              and (:dm or secrecy = 'EVERYBODY' or account_id = :who)
            order by rolled_at desc, id
            limit :most
            """;

    private static final String TALLIES = """
            select account_id, count(*) as rolls, count(*) filter (where "natural" = 20) as twenties,
                   count(*) filter (where "natural" = 1) as ones, avg("natural") as average
            from roll
            where campaign_id = :campaign and evening_id = :evening and secrecy = 'EVERYBODY' and "natural" is not null
            group by account_id
            order by rolls desc, account_id
            """;

    /** The type, the formula, the sum and the dice. */
    record PieceRow(String type, String formula, int sum, List<DieRow> dice) {}

    record DieRow(int sides, int value, boolean kept, boolean minus) {}

    private static final TypeReference<List<PieceRow>> PIECES = new TypeReference<>() {};

    private final JdbcClient database;
    private final JsonMapper mapper;

    PostgresRolls(JdbcClient database, JsonMapper mapper) {
        this.database = database;
        this.mapper = mapper;
    }

    @Override
    public Optional<Roll> find(RollId id) {
        return database.sql("select * from roll where id = :id")
                .param("id", id.value())
                .query((row, number) -> toRoll(row))
                .optional();
    }

    @Override
    public List<Roll> last(CampaignId campaign, Viewer viewer, Instant before, int most) {
        return database.sql(LAST)
                .param("campaign", campaign.value())
                .param("before", before.atOffset(ZoneOffset.UTC))
                .param("dm", viewer.dm())
                .param("who", viewer.account().value())
                .param("most", most)
                .query((row, number) -> toRoll(row))
                .list();
    }

    @Override
    public void add(Roll roll) {
        var aim = roll.aim();
        var against = roll.against();
        database.sql(ADD)
                .param("id", roll.id().value())
                .param("campaign", roll.campaign().value())
                .param("evening", roll.evening().map(PageId::value).orElse(null), Types.OTHER)
                .param("account", roll.by().value())
                .param("creature", roll.creature().map(CreatureId::value).orElse(null), Types.OTHER)
                .param("name", roll.name())
                .param("kind", roll.kind().name())
                .param("key", roll.key())
                .param("label", roll.label())
                .param(
                        "pieces",
                        mapper.writeValueAsString(
                                roll.pieces().stream().map(PostgresRolls::toRow).toList()))
                .param("total", roll.total())
                .param("natural", roll.natural().orElse(null), Types.INTEGER)
                .param("edge", roll.edge().name())
                .param("secrecy", roll.secrecy().name())
                .param("byHand", roll.byHand())
                .param("enamel", roll.enamel().name())
                .param("aimToken", aim.map(it -> it.token().value()).orElse(null), Types.OTHER)
                .param("aimName", aim.map(Aim::name).orElse(null), Types.VARCHAR)
                .param("outcome", aim.flatMap(Aim::outcome).map(Enum::name).orElse(null), Types.VARCHAR)
                .param("portion", aim.flatMap(Aim::portion).map(Enum::name).orElse(null), Types.VARCHAR)
                .param("save", against.map(it -> it.ability().name()).orElse(null), Types.VARCHAR)
                .param("difficulty", against.map(Against::difficulty).orElse(null), Types.INTEGER)
                .param("half", against.map(Against::half).orElse(null), Types.BOOLEAN)
                .param("request", roll.request().orElse(null), Types.OTHER)
                .param("at", roll.at().atOffset(ZoneOffset.UTC))
                .update();
    }

    @Override
    public void settle(Roll roll) {
        database.sql("update roll set portion = :portion where id = :id")
                .param("portion", roll.aim().flatMap(Aim::portion).orElseThrow().name())
                .param("id", roll.id().value())
                .update();
    }

    @Override
    public List<Tally> talliesOf(CampaignId campaign, PageId evening) {
        return database.sql(TALLIES)
                .param("campaign", campaign.value())
                .param("evening", evening.value())
                .query((row, number) -> new Tally(
                        new AccountId(row.getObject("account_id", UUID.class)),
                        row.getInt("rolls"),
                        row.getInt("twenties"),
                        row.getInt("ones"),
                        row.getDouble("average")))
                .list();
    }

    private static PieceRow toRow(RolledPiece piece) {
        return new PieceRow(
                piece.type(),
                piece.formula().text(),
                piece.sum(),
                piece.dice().stream()
                        .map(die -> new DieRow(die.sides(), die.value(), die.kept(), die.minus()))
                        .toList());
    }

    private static RolledPiece toPiece(PieceRow row) {
        return new RolledPiece(
                row.type(),
                Formula.parse(row.formula()).orElseThrow(),
                row.dice().stream()
                        .map(die -> new Die(die.sides(), die.value(), die.kept(), die.minus()))
                        .toList(),
                row.sum());
    }

    private Roll toRoll(ResultSet row) throws SQLException {
        return new Roll(
                new RollId(row.getObject("id", UUID.class)),
                new CampaignId(row.getObject("campaign_id", UUID.class)),
                Optional.ofNullable(row.getObject("evening_id", UUID.class)).map(PageId::new),
                new AccountId(row.getObject("account_id", UUID.class)),
                Optional.ofNullable(row.getObject("creature_id", UUID.class)).map(CreatureId::new),
                row.getString("name"),
                RollKind.valueOf(row.getString("kind")),
                row.getString("key"),
                row.getString("label"),
                mapper.readValue(row.getString("pieces"), PIECES).stream()
                        .map(PostgresRolls::toPiece)
                        .toList(),
                Edge.valueOf(row.getString("edge")),
                Secrecy.valueOf(row.getString("secrecy")),
                row.getBoolean("by_hand"),
                Enamel.valueOf(row.getString("enamel")),
                toAim(row),
                toAgainst(row),
                Optional.ofNullable(row.getObject("request_id", UUID.class)),
                row.getObject("rolled_at", OffsetDateTime.class).toInstant());
    }

    private static Optional<Aim> toAim(ResultSet row) throws SQLException {
        var token = row.getObject("aim_token_id", UUID.class);
        if (token == null) {
            return Optional.empty();
        }
        return Optional.of(new Aim(
                new TokenId(token),
                row.getString("aim_name"),
                Optional.ofNullable(row.getString("outcome")).map(Outcome::valueOf),
                Optional.ofNullable(row.getString("portion")).map(Portion::valueOf)));
    }

    private static Optional<Against> toAgainst(ResultSet row) throws SQLException {
        var save = row.getString("save");
        return save == null
                ? Optional.empty()
                : Optional.of(new Against(Ability.valueOf(save), row.getInt("difficulty"), row.getBoolean("half")));
    }
}
