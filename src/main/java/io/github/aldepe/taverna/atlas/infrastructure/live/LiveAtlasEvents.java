package io.github.aldepe.taverna.atlas.infrastructure.live;

import io.github.aldepe.taverna.atlas.application.AtlasEventsPort;
import io.github.aldepe.taverna.atlas.domain.WorldMapChanged;
import io.github.aldepe.taverna.live.Listeners;
import io.github.aldepe.taverna.shared.Viewer;
import org.springframework.stereotype.Component;

/** Before a message exists, the event has already been turned into what that person can see. */
@Component
class LiveAtlasEvents implements AtlasEventsPort {

    private final Listeners listeners;

    LiveAtlasEvents(Listeners listeners) {
        this.listeners = listeners;
    }

    @Override
    public void publish(WorldMapChanged event) {
        listeners.tell(
                event.campaign(),
                listener -> event.seenBy(new Viewer(listener.account(), listener.dm()))
                        .map(AtlasMessage::of));
    }
}
