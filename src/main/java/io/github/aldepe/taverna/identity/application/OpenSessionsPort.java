package io.github.aldepe.taverna.identity.application;

import io.github.aldepe.taverna.shared.AccountId;
import java.util.UUID;

public interface OpenSessionsPort {

    void closeAll(AccountId account);

    void closeAllExcept(AccountId account, UUID session);
}
