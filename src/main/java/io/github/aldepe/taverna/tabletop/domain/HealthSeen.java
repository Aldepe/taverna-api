package io.github.aldepe.taverna.tabletop.domain;

/** The health of somebody, as another person gets to know it. */
public sealed interface HealthSeen {

    record Numbers(Health health) implements HealthSeen {}

    /** How much is left, from 0 to 100. */
    record Bar(int part) implements HealthSeen {}

    record Word(Wounds wounds) implements HealthSeen {}
}
