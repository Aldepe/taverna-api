package io.github.aldepe.taverna.dice.domain;

import io.github.aldepe.taverna.shared.AccountId;

/** How somebody has done with the dice of twenty in an evening. */
public record Tally(AccountId account, int rolls, int twenties, int ones, double average) {}
