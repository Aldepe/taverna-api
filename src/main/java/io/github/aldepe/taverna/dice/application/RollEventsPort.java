package io.github.aldepe.taverna.dice.application;

import io.github.aldepe.taverna.dice.domain.Roll;

/** Tells it to whoever is at the table, to each one what they can see. */
public interface RollEventsPort {

    void rolled(Roll roll);

    /** Somebody has decided how much of it gets to whoever it was against. */
    void settled(Roll roll);
}
