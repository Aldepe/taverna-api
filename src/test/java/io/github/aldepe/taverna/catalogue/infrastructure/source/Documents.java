package io.github.aldepe.taverna.catalogue.infrastructure.source;

import io.github.aldepe.taverna.catalogue.domain.Entry;
import io.github.aldepe.taverna.catalogue.infrastructure.source.SpanishDocument.Edition;
import io.github.aldepe.taverna.catalogue.infrastructure.view.SheetJsons;
import java.time.Clock;
import java.util.List;
import java.util.stream.Stream;
import tools.jackson.databind.json.JsonMapper;

/** What comes with the application, for the tests that do not start it. */
public final class Documents {

    private Documents() {}

    public static List<Entry> inSpanish() {
        return Stream.of(Edition.NEW, Edition.OLD)
                .map(edition ->
                        new SpanishDocument(edition, JsonMapper.shared(), SheetJsons.create(), Clock.systemUTC()))
                .flatMap(document -> document.read(document.list()).stream())
                .toList();
    }
}
