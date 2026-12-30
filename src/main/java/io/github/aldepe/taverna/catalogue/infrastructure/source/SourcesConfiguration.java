package io.github.aldepe.taverna.catalogue.infrastructure.source;

import io.github.aldepe.taverna.catalogue.application.CatalogueUpdate;
import io.github.aldepe.taverna.catalogue.application.KeepUpToDate;
import io.github.aldepe.taverna.catalogue.infrastructure.source.SpanishDocument.Edition;
import io.github.aldepe.taverna.catalogue.infrastructure.view.SheetJson;
import java.net.URI;
import java.time.Clock;
import java.util.Optional;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnExpression;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import tools.jackson.databind.json.JsonMapper;

@Configuration(proxyBeanMethods = false)
class SourcesConfiguration {

    @Bean
    CatalogueUpdate catalogueUpdate(KeepUpToDate keep) {
        return new CatalogueUpdate(keep);
    }

    @Bean
    SpanishDocument newDocument(JsonMapper mapper, SheetJson sheets, Clock clock) {
        return new SpanishDocument(Edition.NEW, mapper, sheets, clock);
    }

    @Bean
    SpanishDocument oldDocument(JsonMapper mapper, SheetJson sheets, Clock clock) {
        return new SpanishDocument(Edition.OLD, mapper, sheets, clock);
    }

    /** Without an address, there are only the documents. */
    @Bean
    @ConditionalOnExpression("!'${taverna.catalogue.public-api}'.isEmpty()")
    PublicApi publicApi(@Value("${taverna.catalogue.public-api}") URI address, JsonMapper mapper, Clock clock) {
        return new PublicApi(new Courier(address, mapper), clock);
    }

    /** The same: without an address, nobody can choose any. */
    @Bean
    OpenBooks openBooks(
            @Value("${taverna.catalogue.open-books}") String address,
            SpanishDocument newDocument,
            JsonMapper mapper,
            Clock clock) {
        return new OpenBooks(
                Optional.of(address).filter(it -> !it.isBlank()).map(URI::create), newDocument, mapper, clock);
    }
}
