package io.github.aldepe.taverna.tabletop.infrastructure.live;

import io.github.aldepe.taverna.platform.LiveTypes;
import io.github.aldepe.taverna.tabletop.infrastructure.view.HealthView;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
class TableContract {

    @Bean
    LiveTypes tableTypes() {
        return LiveTypes.of(TableCommand.class, CombatCommand.class, TableMessage.class, HealthView.class);
    }
}
