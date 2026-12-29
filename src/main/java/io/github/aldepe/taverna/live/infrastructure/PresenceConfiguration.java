package io.github.aldepe.taverna.live.infrastructure;

import io.github.aldepe.taverna.live.application.Presence;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
class PresenceConfiguration {

    @Bean
    Presence presence() {
        return new Presence();
    }
}
