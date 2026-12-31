package io.github.aldepe.taverna.archive.infrastructure.rows;

import io.github.aldepe.taverna.archive.domain.ArchiveProblem;
import io.github.aldepe.taverna.archive.domain.Parcel;
import io.github.aldepe.taverna.archive.infrastructure.rows.RowStore.Rows;
import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.shared.RefusedException;
import java.sql.SQLException;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import javax.sql.DataSource;
import org.flywaydb.core.Flyway;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.datasource.SingleConnectionDataSource;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

/**
 * Brings the rows of an older version up to date. It makes a corner in the database with the tables as they were then, puts
 * the rows in it, and lets Flyway do with them what it did with everything else. So there is nothing to write twice when
 * the tables change.
 */
@Component
class Modernizer {

    private final DataSource database;
    private final JsonMapper mapper;

    Modernizer(DataSource database, JsonMapper mapper) {
        this.database = database;
        this.mapper = mapper;
    }

    Parcel modernise(Parcel parcel, int schema) {
        var corner = "arrival_" + UUID.randomUUID().toString().replace("-", "");
        try {
            migrate(corner, String.valueOf(schema));
            var campaign = put(parcel, corner);
            migrate(corner, "latest");
            return take(campaign, corner);
        } finally {
            JdbcClient.create(database)
                    .sql("drop schema if exists " + corner + " cascade")
                    .update();
        }
    }

    private void migrate(String corner, String version) {
        Flyway.configure()
                .dataSource(database)
                .schemas(corner)
                .createSchemas(true)
                .target(version)
                .load()
                .migrate();
    }

    private CampaignId put(Parcel parcel, String corner) {
        return in(corner, client -> {
            var store = new RowStore(client, mapper);
            var rows = new Rows();
            parcel.rows()
                    .forEach((table, some) -> some.stream()
                            .map(store::read)
                            .forEach(row -> rows.add(table, store.keyOf(table, row), row)));
            store.prune(rows, (way, values) -> Set.of());
            store.insert(rows);
            return rows.of(CampaignRows.CAMPAIGN).stream()
                    .map(row -> new CampaignId(UUID.fromString(row.get("id").asString())))
                    .findFirst()
                    .orElseThrow(() -> new RefusedException(ArchiveProblem.FILE_NOT_VALID));
        });
    }

    private Parcel take(CampaignId campaign, String corner) {
        return in(corner, client -> new CampaignRows(client, mapper, this).read(campaign));
    }

    /** In a connection of its own that only sees that corner, and what is common to all of them. */
    private <T> T in(String corner, Function<JdbcClient, T> work) {
        try (var connection = database.getConnection()) {
            var before = connection.getSchema();
            var only = new SingleConnectionDataSource(connection, true);
            var client = JdbcClient.create(only);
            client.sql("set search_path to " + corner + ", " + before).update();
            try {
                return work.apply(client);
            } finally {
                client.sql("set search_path to " + before).update();
            }
        } catch (SQLException error) {
            throw new IllegalStateException("The rows of another version could not be read", error);
        }
    }
}
