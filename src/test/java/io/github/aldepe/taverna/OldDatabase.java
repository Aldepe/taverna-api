package io.github.aldepe.taverna;

import java.util.List;
import javax.sql.DataSource;
import org.flywaydb.core.Flyway;
import org.springframework.jdbc.core.simple.JdbcClient;

/** The one of somebody who was already playing with an older version, in a corner of the database of the tests. */
public final class OldDatabase {

    private final String schema;
    private final DataSource database;
    private final JdbcClient jdbc;

    public OldDatabase(String schema, DataSource database, String version) {
        this.schema = schema;
        this.database = database;
        this.jdbc = JdbcClient.create(database);
        migrateTo(version);
    }

    public void update() {
        migrateTo("latest");
    }

    private void migrateTo(String version) {
        Flyway.configure()
                .dataSource(database)
                .schemas(schema)
                .target(version)
                .load()
                .migrate();
    }

    public void insert(String table, String columns, String values) {
        jdbc.sql("insert into %s.%s (%s) values (%s)".formatted(schema, table, columns, values))
                .update();
    }

    /** The tables are written with {@code old.} in front. */
    public <T> T read(String sql, Class<T> type) {
        return jdbc.sql(sql.replace("old.", schema + ".")).query(type).single();
    }

    public <T> List<T> readAll(String sql, Class<T> type) {
        return jdbc.sql(sql.replace("old.", schema + ".")).query(type).list();
    }
}
