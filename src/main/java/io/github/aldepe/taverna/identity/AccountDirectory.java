package io.github.aldepe.taverna.identity;

import io.github.aldepe.taverna.shared.AccountId;
import java.util.Collection;
import java.util.Map;

/** The names that people show to each other. The email address is never one of them. */
public interface AccountDirectory {

    Map<AccountId, String> namesOf(Collection<AccountId> accounts);
}
