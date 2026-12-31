package io.github.aldepe.taverna.atlas.infrastructure.live;

import io.github.aldepe.taverna.platform.LiveTypes;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
class AtlasContract {

    @Bean
    LiveTypes atlasTypes() {
        return LiveTypes.of(AtlasMessage.class);
    }
}
