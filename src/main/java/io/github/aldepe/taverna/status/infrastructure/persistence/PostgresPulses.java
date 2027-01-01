package io.github.aldepe.taverna.status.infrastructure.persistence;

import io.github.aldepe.taverna.status.application.PulseRepositoryPort;
import io.github.aldepe.taverna.status.domain.Pulse;
import io.github.aldepe.taverna.status.domain.Speed;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class PostgresPulses implements PulseRepositoryPort {

    private static final String ADD = """
            insert into pulse (at, answers, half, most, slow, here, messages, failures, processor, memory, database)
            values (:at, :answers, :half, :most, :slow, :here, :messages, :failures, :processor, :memory, :database)
            on conflict do nothing
            """;

    private final JdbcClient database;

    PostgresPulses(JdbcClient database) {
        this.database = database;
    }

    @Override
    public void add(Pulse pulse) {
        database.sql(ADD)
                .param("at", pulse.at().atOffset(ZoneOffset.UTC))
                .param("answers", pulse.speed().answers())
                .param("half", pulse.speed().half())
                .param("most", pulse.speed().most())
                .param("slow", pulse.speed().slow())
                .param("here", pulse.here())
                .param("messages", pulse.messages())
                .param("failures", pulse.failures())
                .param("processor", pulse.processor())
                .param("memory", pulse.memory())
                .param("database", pulse.database())
                .update();
    }

    @Override
    public List<Pulse> since(Instant when) {
        return database.sql("select * from pulse where at >= :when order by at")
                .param("when", when.atOffset(ZoneOffset.UTC))
                .query((row, number) -> new Pulse(
                        row.getObject("at", OffsetDateTime.class).toInstant(),
                        new Speed(
                                row.getInt("answers"),
                                row.getDouble("half"),
                                row.getDouble("most"),
                                row.getDouble("slow")),
                        row.getInt("here"),
                        row.getInt("messages"),
                        row.getInt("failures"),
                        row.getDouble("processor"),
                        row.getLong("memory"),
                        row.getDouble("database")))
                .list();
    }

    @Override
    public void forgetBefore(Instant when) {
        database.sql("delete from pulse where at < :when")
                .param("when", when.atOffset(ZoneOffset.UTC))
                .update();
    }
}
