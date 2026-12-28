package io.github.aldepe.taverna.status.infrastructure;

import io.github.aldepe.taverna.status.application.RecordServerStart;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

@Component
class ServerStartRecorder implements ApplicationRunner {

    private final RecordServerStart recordServerStart;

    ServerStartRecorder(RecordServerStart recordServerStart) {
        this.recordServerStart = recordServerStart;
    }

    @Override
    public void run(ApplicationArguments arguments) {
        recordServerStart.execute();
    }
}
