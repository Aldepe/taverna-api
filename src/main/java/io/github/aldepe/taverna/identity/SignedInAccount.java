package io.github.aldepe.taverna.identity;

import io.github.aldepe.taverna.shared.AccountId;
import java.util.UUID;

/** Who is making the request, and from which of their open sessions. */
public record SignedInAccount(AccountId id, UUID session) {}
