package io.github.aldepe.taverna.heroes.application;

import io.github.aldepe.taverna.heroes.domain.HeroEvent;

/** Tells it to whoever has the campaign open, to each one what they can see. Only after everything has been saved. */
public interface HeroEventsPort {

    void publish(HeroEvent event);
}
