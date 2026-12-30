package io.github.aldepe.taverna.dice.application;

import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.Enamel;
import java.util.Optional;

/** Which dice each person has. */
public interface DiceSetRepositoryPort {

    Optional<Enamel> of(AccountId account);

    void save(AccountId account, Enamel enamel);
}
