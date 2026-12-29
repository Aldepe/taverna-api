package io.github.aldepe.taverna.tabletop.infrastructure.live;

import io.github.aldepe.taverna.live.Listener;
import io.github.aldepe.taverna.live.Listeners;
import io.github.aldepe.taverna.tabletop.application.TableEventsPort;
import io.github.aldepe.taverna.tabletop.domain.TableEvent;
import io.github.aldepe.taverna.tabletop.domain.Viewer;
import org.springframework.stereotype.Component;

/** Before a message exists, the event has already been turned into what that person can see. */
@Component
class LiveTableEvents implements TableEventsPort {

    private final Listeners listeners;

    LiveTableEvents(Listeners listeners) {
        this.listeners = listeners;
    }

    @Override
    public void publish(TableEvent event) {
        listeners.tell(
                event.campaign(), listener -> event.seenBy(viewerOf(listener)).map(TableMessage::of));
    }

    private static Viewer viewerOf(Listener listener) {
        return new Viewer(listener.account(), listener.dm());
    }
}
