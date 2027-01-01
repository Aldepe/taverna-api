package io.github.aldepe.taverna.failures.infrastructure.persistence;

import io.github.aldepe.taverna.failures.application.FailureRepositoryPort;
import io.github.aldepe.taverna.failures.domain.Failure;
import io.github.aldepe.taverna.failures.domain.Mishap;
import io.github.aldepe.taverna.failures.domain.Side;
import io.github.aldepe.taverna.shared.AccountId;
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

@Repository
class PostgresFailures implements FailureRepositoryPort {

    /** In one go, because the same thing can fail to several people at the same time. */
    private static final String ADD = """
            insert into failure (fingerprint, code, side, doing, message, trace, browser, account_id, first_at, last_at,
                                 times, seen)
            values (:fingerprint, :code, :side, :doing, :message, :trace, :browser, :who, :now, :now, 1, false)
            on conflict (fingerprint) do update
                set message = excluded.message, trace = excluded.trace, browser = excluded.browser,
                    account_id = excluded.account_id, last_at = excluded.last_at, times = failure.times + 1, seen = false
            returning code
            """;

    private final JdbcClient database;

    PostgresFailures(JdbcClient database) {
        this.database = database;
    }

    @Override
    public String add(Mishap mishap, String newCode, Instant now) {
        return database.sql(ADD)
                .param("fingerprint", mishap.fingerprint())
                .param("code", newCode)
                .param("side", mishap.side().name())
                .param("doing", mishap.doing())
                .param("message", mishap.message())
                .param("trace", mishap.trace())
                .param("browser", mishap.browser())
                .param("who", mishap.who().map(AccountId::value).orElse(null), Types.OTHER)
                .param("now", now.atOffset(ZoneOffset.UTC))
                .query(String.class)
                .single();
    }

    @Override
    public List<Failure> last(int most) {
        return database.sql("select * from failure order by last_at desc, code limit :most")
                .param("most", most)
                .query((row, number) -> toFailure(row))
                .list();
    }

    private static Failure toFailure(ResultSet row) throws SQLException {
        var mishap = new Mishap(
                Side.valueOf(row.getString("side")),
                row.getString("doing"),
                row.getString("message"),
                row.getString("trace"),
                row.getString("browser"),
                Optional.ofNullable(row.getObject("account_id", UUID.class)).map(AccountId::new));
        return new Failure(
                row.getString("code"),
                mishap,
                row.getObject("first_at", OffsetDateTime.class).toInstant(),
                row.getObject("last_at", OffsetDateTime.class).toInstant(),
                row.getInt("times"),
                row.getBoolean("seen"));
    }

    @Override
    public int countUnseen() {
        return database.sql("select count(*) from failure where not seen")
                .query(Integer.class)
                .single();
    }

    @Override
    public int countSince(Instant when) {
        return database.sql("select count(*) from failure where last_at >= :when")
                .param("when", when.atOffset(ZoneOffset.UTC))
                .query(Integer.class)
                .single();
    }

    @Override
    public void markAllAsSeen() {
        database.sql("update failure set seen = true where not seen").update();
    }

    @Override
    public void forgetBefore(Instant when) {
        database.sql("delete from failure where last_at < :when")
                .param("when", when.atOffset(ZoneOffset.UTC))
                .update();
    }
}
