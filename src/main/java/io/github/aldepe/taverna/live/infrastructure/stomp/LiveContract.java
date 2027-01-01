package io.github.aldepe.taverna.live.infrastructure.stomp;

import io.github.aldepe.taverna.platform.LiveTypes;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
class LiveContract {

    @Bean
    LiveTypes presenceTypes() {
        return LiveTypes.of(PresenceMessage.class, AnswerMessage.class, ComfortController.ComfortCommand.class);
    }
}
