package io.github.aldepe.taverna.copies.infrastructure;

import io.github.aldepe.taverna.copies.application.ContentMarkPort;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class PostgresMark implements ContentMarkPort {

    private final JdbcClient database;

    PostgresMark(JdbcClient database) {
        this.database = database;
    }

    @Override
    public String read() {
        return database.sql("select mark from content_mark").query(String.class).single();
    }
}
