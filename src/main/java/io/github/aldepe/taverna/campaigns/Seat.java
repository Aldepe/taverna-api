package io.github.aldepe.taverna.campaigns;

import io.github.aldepe.taverna.shared.AccountId;

/** The place of somebody in a campaign: they run it, or they play in it. */
public record Seat(AccountId account, boolean dm) {}
