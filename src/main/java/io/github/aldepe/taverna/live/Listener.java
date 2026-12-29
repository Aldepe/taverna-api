package io.github.aldepe.taverna.live;

import io.github.aldepe.taverna.shared.AccountId;

/** Somebody who has a campaign open now. The same person can have two devices, and each one listens by itself. */
public record Listener(String device, AccountId account, boolean dm) {}
