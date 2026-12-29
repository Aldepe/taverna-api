package io.github.aldepe.taverna.tabletop.application;

import io.github.aldepe.taverna.tabletop.domain.TableEvent;

/** Tells it to whoever is at the table, to each one what they can see. Only after everything has been saved. */
public interface TableEventsPort {
    void publish(TableEvent event);
}
