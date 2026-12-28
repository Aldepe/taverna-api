package io.github.aldepe.taverna;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.security.autoconfigure.UserDetailsServiceAutoConfiguration;

/** The default user of Spring Boot is left out: accounts will have their own module. */
@SpringBootApplication(exclude = UserDetailsServiceAutoConfiguration.class)
public class TavernaApplication {

    public static void main(String[] args) {
        SpringApplication.run(TavernaApplication.class, args);
    }
}
