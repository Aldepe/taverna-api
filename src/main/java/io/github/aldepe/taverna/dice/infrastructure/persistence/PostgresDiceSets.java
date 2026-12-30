package io.github.aldepe.taverna.dice.infrastructure.persistence;

import io.github.aldepe.taverna.dice.application.DiceSetRepositoryPort;
import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.Enamel;
import java.util.Optional;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class PostgresDiceSets implements DiceSetRepositoryPort {

    private final JdbcClient database;

    PostgresDiceSets(JdbcClient database) {
        this.database = database;
    }

    @Override
    public Optional<Enamel> of(AccountId account) {
        return database.sql("select enamel from dice_set where account_id = :account")
                .param("account", account.value())
                .query(String.class)
                .optional()
                .map(Enamel::valueOf);
    }

    @Override
    public void save(AccountId account, Enamel enamel) {
        database.sql("""
                        insert into dice_set (account_id, enamel) values (:account, :enamel)
                        on conflict (account_id) do update set enamel = excluded.enamel
                        """)
                .param("account", account.value())
                .param("enamel", enamel.name())
                .update();
    }
}
