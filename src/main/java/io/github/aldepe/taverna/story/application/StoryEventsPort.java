package io.github.aldepe.taverna.story.application;

import io.github.aldepe.taverna.story.domain.StoryEvent;

/** Tells it to whoever has the campaign open, to each one what they can see. Only after everything has been saved. */
public interface StoryEventsPort {
    void publish(StoryEvent event);
}
