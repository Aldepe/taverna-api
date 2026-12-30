package io.github.aldepe.taverna.dice.infrastructure.live;

import io.github.aldepe.taverna.dice.application.RollEventsPort;
import io.github.aldepe.taverna.dice.domain.Roll;
import io.github.aldepe.taverna.dice.infrastructure.live.RollMessage.RollSettledMessage;
import io.github.aldepe.taverna.dice.infrastructure.live.RollMessage.RolledMessage;
import io.github.aldepe.taverna.dice.infrastructure.view.RollView;
import io.github.aldepe.taverna.live.Listeners;
import io.github.aldepe.taverna.platform.LiveTypes;
import io.github.aldepe.taverna.shared.Viewer;
import java.util.function.Function;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.stereotype.Component;

/** Before a message exists, the roll has already been turned into what that person can see. */
@Component
class LiveRollEvents implements RollEventsPort {

    private final Listeners listeners;

    LiveRollEvents(Listeners listeners) {
        this.listeners = listeners;
    }

    @Override
    public void rolled(Roll roll) {
        tell(roll, RolledMessage::new);
    }

    @Override
    public void settled(Roll roll) {
        tell(roll, RollSettledMessage::new);
    }

    private void tell(Roll roll, Function<RollView, RollMessage> how) {
        listeners.tell(
                roll.campaign(),
                listener -> roll.seenBy(new Viewer(listener.account(), listener.dm()))
                        .map(RollView::of)
                        .map(how));
    }

    @Configuration(proxyBeanMethods = false)
    static class Contract {

        @Bean
        LiveTypes rollTypes() {
            return LiveTypes.of(RollMessage.class);
        }
    }
}
