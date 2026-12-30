package io.github.aldepe.taverna.heroes.infrastructure.live;

import io.github.aldepe.taverna.heroes.application.HeroEventsPort;
import io.github.aldepe.taverna.heroes.domain.HeroEvent;
import io.github.aldepe.taverna.live.Listeners;
import io.github.aldepe.taverna.platform.LiveTypes;
import io.github.aldepe.taverna.shared.Viewer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.stereotype.Component;

/** Before a message exists, the event has already been turned into what that person can see. */
@Component
class LiveHeroEvents implements HeroEventsPort {

    private final Listeners listeners;

    LiveHeroEvents(Listeners listeners) {
        this.listeners = listeners;
    }

    @Override
    public void publish(HeroEvent event) {
        listeners.tell(
                event.campaign(),
                listener -> event.seenBy(new Viewer(listener.account(), listener.dm()))
                        .map(HeroMessage::of));
    }

    @Configuration(proxyBeanMethods = false)
    static class Contract {

        @Bean
        LiveTypes heroTypes() {
            return LiveTypes.of(HeroMessage.class);
        }
    }
}
