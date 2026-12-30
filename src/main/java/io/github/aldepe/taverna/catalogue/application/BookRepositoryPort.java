package io.github.aldepe.taverna.catalogue.application;

import io.github.aldepe.taverna.shared.AccountId;
import java.util.Set;

/** The books that each DM wants in all of their campaigns. */
public interface BookRepositoryPort {

    Set<String> of(AccountId dm);

    void add(AccountId dm, String book);

    void remove(AccountId dm, String book);
}
