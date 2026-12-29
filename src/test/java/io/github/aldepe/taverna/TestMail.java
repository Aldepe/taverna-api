package io.github.aldepe.taverna;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.test.context.DynamicPropertyRegistrar;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.wait.strategy.Wait;

/** A real mail server that keeps every message instead of delivering it. The same one as in development. */
@TestConfiguration(proxyBeanMethods = false)
public class TestMail {

    private static final int SMTP = 1025;
    private static final int WEB = 8025;

    @Bean
    GenericContainer<?> mailServer() {
        return new GenericContainer<>("axllent/mailpit:v1.35.1")
                .withExposedPorts(SMTP, WEB)
                .waitingFor(Wait.forHttp("/readyz").forPort(WEB));
    }

    @Bean
    DynamicPropertyRegistrar mailSettings(GenericContainer<?> mailServer) {
        return properties -> {
            properties.add("spring.mail.host", mailServer::getHost);
            properties.add("spring.mail.port", () -> mailServer.getMappedPort(SMTP));
        };
    }

    @Bean
    Mailbox mailbox(GenericContainer<?> mailServer) {
        return new Mailbox("http://" + mailServer.getHost() + ":" + mailServer.getMappedPort(WEB));
    }
}
