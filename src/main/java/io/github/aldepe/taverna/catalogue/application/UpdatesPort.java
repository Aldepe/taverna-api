package io.github.aldepe.taverna.catalogue.application;

import io.github.aldepe.taverna.catalogue.domain.EntrySource;

/** Brings what is new from a source, and nobody has to wait for it. */
public interface UpdatesPort {

    /** Refuses when it is already doing it, or when it has just done it. */
    void ask(EntrySource source);
}
