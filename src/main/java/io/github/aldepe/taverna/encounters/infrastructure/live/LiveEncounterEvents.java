package io.github.aldepe.taverna.encounters.infrastructure.live;

import io.github.aldepe.taverna.encounters.application.EncounterEventsPort;
import io.github.aldepe.taverna.encounters.application.Prepared;
import io.github.aldepe.taverna.encounters.infrastructure.live.EncounterMessage.EncounterChangedMessage;
import io.github.aldepe.taverna.encounters.infrastructure.view.EncounterView;
import io.github.aldepe.taverna.live.Listener;
import io.github.aldepe.taverna.live.Listeners;
import io.github.aldepe.taverna.platform.LiveTypes;
import java.util.Optional;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.stereotype.Component;

@Component
class LiveEncounterEvents implements EncounterEventsPort {

    private final Listeners listeners;

    LiveEncounterEvents(Listeners listeners) {
        this.listeners = listeners;
    }

    @Override
    public void changed(Prepared encounter) {
        var message = new EncounterChangedMessage(EncounterView.of(encounter));
        listeners.tell(
                encounter.encounter().campaign(),
                listener -> Optional.of(listener).filter(Listener::dm).map(dm -> message));
    }

    @Configuration(proxyBeanMethods = false)
    static class Contract {

        @Bean
        LiveTypes encounterTypes() {
            return LiveTypes.of(EncounterMessage.class);
        }
    }
}
