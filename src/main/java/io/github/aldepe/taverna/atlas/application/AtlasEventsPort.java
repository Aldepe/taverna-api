package io.github.aldepe.taverna.atlas.application;

import io.github.aldepe.taverna.atlas.domain.WorldMapChanged;

/** Tells it to whoever has the campaign open, to each one what they can see. Only after everything has been saved. */
public interface AtlasEventsPort {
    void publish(WorldMapChanged event);
}
