package io.github.aldepe.taverna.encounters.application;

/** The DM can have the same encounter open in two devices. Nobody else finds out. */
public interface EncounterEventsPort {
    void changed(Prepared encounter);
}
