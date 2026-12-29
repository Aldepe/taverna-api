package io.github.aldepe.taverna.story.infrastructure.live;

import io.github.aldepe.taverna.live.Listeners;
import io.github.aldepe.taverna.shared.Viewer;
import io.github.aldepe.taverna.story.application.StoryEventsPort;
import io.github.aldepe.taverna.story.domain.StoryEvent;
import org.springframework.stereotype.Component;

/** Before a message exists, the event has already been turned into what that person can see. */
@Component
class LiveStoryEvents implements StoryEventsPort {

    private final Listeners listeners;

    LiveStoryEvents(Listeners listeners) {
        this.listeners = listeners;
    }

    @Override
    public void publish(StoryEvent event) {
        listeners.tell(
                event.campaign(),
                listener -> event.seenBy(new Viewer(listener.account(), listener.dm()))
                        .map(StoryMessage::of));
    }
}
