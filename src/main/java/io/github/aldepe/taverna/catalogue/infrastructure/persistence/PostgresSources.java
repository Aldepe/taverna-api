package io.github.aldepe.taverna.catalogue.infrastructure.persistence;

import io.github.aldepe.taverna.catalogue.application.SourceRepositoryPort;
import io.github.aldepe.taverna.catalogue.domain.EntrySource;
import io.github.aldepe.taverna.catalogue.domain.SourceState;
import io.github.aldepe.taverna.catalogue.domain.SourceState.SourceStatus;
import io.github.aldepe.taverna.catalogue.domain.SourceState.SourceTrouble;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class PostgresSources implements SourceRepositoryPort {

    private final JdbcClient database;

    PostgresSources(JdbcClient database) {
        this.database = database;
    }

    @Override
    public List<SourceState> all() {
        return database.sql("select * from catalogue_source order by source")
                .query((row, number) -> toState(row))
                .list();
    }

    /** Whoever asks for it to change it goes first, and the others wait. */
    @Override
    public Optional<SourceState> find(EntrySource source) {
        return database.sql("select * from catalogue_source where source = :source for update")
                .param("source", source.name())
                .query((row, number) -> toState(row))
                .optional();
    }

    @Override
    public void save(SourceState state) {
        database.sql("""
                        insert into catalogue_source
                            (source, edition, state, began_at, ended_at, succeeded_at, added, problem)
                        values (:source, :edition, :state, :beganAt, :endedAt, :succeededAt, :added, :trouble)
                        on conflict (source) do update set
                            edition = excluded.edition, state = excluded.state, began_at = excluded.began_at,
                            ended_at = excluded.ended_at, succeeded_at = excluded.succeeded_at,
                            added = excluded.added, problem = excluded.problem
                        """)
                .param("source", state.source().name())
                .param("edition", state.edition())
                .param("state", state.state().name())
                .param("beganAt", state.beganAt().atOffset(ZoneOffset.UTC))
                .param("endedAt", column(state.endedAt()), Types.TIMESTAMP_WITH_TIMEZONE)
                .param("succeededAt", column(state.succeededAt()), Types.TIMESTAMP_WITH_TIMEZONE)
                .param("added", state.added())
                .param("trouble", state.trouble().map(Enum::name).orElse(null), Types.VARCHAR)
                .update();
    }

    private static OffsetDateTime column(Optional<Instant> moment) {
        return moment.map(it -> it.atOffset(ZoneOffset.UTC)).orElse(null);
    }

    private static SourceState toState(ResultSet row) throws SQLException {
        return new SourceState(
                EntrySource.valueOf(row.getString("source")),
                row.getString("edition"),
                SourceStatus.valueOf(row.getString("state")),
                row.getObject("began_at", OffsetDateTime.class).toInstant(),
                moment(row, "ended_at"),
                moment(row, "succeeded_at"),
                row.getInt("added"),
                Optional.ofNullable(row.getString("problem")).map(SourceTrouble::valueOf));
    }

    private static Optional<Instant> moment(ResultSet row, String column) throws SQLException {
        return Optional.ofNullable(row.getObject(column, OffsetDateTime.class)).map(OffsetDateTime::toInstant);
    }
}
