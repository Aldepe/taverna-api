package io.github.aldepe.taverna.platform;

import com.fasterxml.jackson.annotation.JsonSubTypes;
import io.swagger.v3.core.converter.AnnotatedType;
import io.swagger.v3.core.converter.ModelConverters;
import io.swagger.v3.oas.annotations.OpenAPIDefinition;
import io.swagger.v3.oas.annotations.info.Info;
import io.swagger.v3.oas.annotations.servers.Server;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.media.Discriminator;
import io.swagger.v3.oas.models.media.Schema;
import java.util.List;
import java.util.Set;
import org.springdoc.core.customizers.OpenApiCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
@OpenAPIDefinition(info = @Info(title = "Taverna API", version = "v1"), servers = @Server(url = "/"))
class OpenApiConfiguration {

    private static final String TYPE = "type";

    /** Adds to the contract what travels through the WebSocket. */
    @Bean
    OpenApiCustomizer liveTypes(List<LiveTypes> modules) {
        return api ->
                modules.stream().flatMap(module -> module.types().stream()).forEach(type -> describe(api, type));
    }

    private static void describe(OpenAPI api, Class<?> type) {
        var family = type.getAnnotation(JsonSubTypes.class);
        if (family == null) {
            add(api, type);
            return;
        }
        var anyOfThem = new Schema<>().discriminator(new Discriminator().propertyName(TYPE));
        for (var member : family.value()) {
            var schema = add(api, member.value());
            schema.addProperty(
                    TYPE, new Schema<String>().types(Set.of("string"))._const(member.name()));
            schema.addRequiredItem(TYPE);
            anyOfThem.addOneOfItem(new Schema<>().$ref(member.value().getSimpleName()));
        }
        api.getComponents().addSchemas(type.getSimpleName(), anyOfThem);
    }

    /** With everything that it mentions. */
    private static Schema<?> add(OpenAPI api, Class<?> type) {
        var found = ModelConverters.getInstance(true).resolveAsResolvedSchema(new AnnotatedType(type));
        found.referencedSchemas.forEach((name, schema) -> {
            if (!api.getComponents().getSchemas().containsKey(name)) {
                api.getComponents().addSchemas(name, schema);
            }
        });
        api.getComponents().addSchemas(type.getSimpleName(), found.schema);
        return found.schema;
    }
}
