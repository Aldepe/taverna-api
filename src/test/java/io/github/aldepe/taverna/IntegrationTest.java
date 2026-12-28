package io.github.aldepe.taverna;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import org.junit.jupiter.api.Tag;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;

/**
 * The whole server with a real database. All these tests share one server, so it only starts once.
 *
 * <p>The quick ones, without Docker: ./mvnw test -DexcludedGroups=integration
 */
@Tag("integration")
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestDatabase.class)
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
public @interface IntegrationTest {}
