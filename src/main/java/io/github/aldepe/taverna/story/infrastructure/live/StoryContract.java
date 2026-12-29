package io.github.aldepe.taverna.story.infrastructure.live;

import io.github.aldepe.taverna.platform.LiveTypes;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
class StoryContract {

    @Bean
    LiveTypes storyTypes() {
        return LiveTypes.of(StoryMessage.class);
    }
}
