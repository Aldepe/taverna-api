package io.github.aldepe.taverna.catalogue.infrastructure.persistence;

import io.github.aldepe.taverna.catalogue.application.BookRepositoryPort;
import io.github.aldepe.taverna.shared.AccountId;
import java.util.HashSet;
import java.util.Set;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class PostgresBooks implements BookRepositoryPort {

    private final JdbcClient database;

    PostgresBooks(JdbcClient database) {
        this.database = database;
    }

    @Override
    public Set<String> of(AccountId dm) {
        return new HashSet<>(database.sql("select book from account_book where account_id = :dm")
                .param("dm", dm.value())
                .query(String.class)
                .list());
    }

    @Override
    public void add(AccountId dm, String book) {
        database.sql("insert into account_book (account_id, book) values (:dm, :book) on conflict do nothing")
                .param("dm", dm.value())
                .param("book", book)
                .update();
    }

    @Override
    public void remove(AccountId dm, String book) {
        database.sql("delete from account_book where account_id = :dm and book = :book")
                .param("dm", dm.value())
                .param("book", book)
                .update();
    }
}
