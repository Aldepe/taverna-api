package io.github.aldepe.taverna.catalogue.infrastructure.source;

import io.github.aldepe.taverna.catalogue.domain.Entry;
import io.github.aldepe.taverna.catalogue.infrastructure.view.SheetJsons;
import java.time.Clock;
import java.util.List;
import tools.jackson.databind.json.JsonMapper;

/** What comes with the application, for the tests that do not start it. */
public final class Documents {

    private Documents() {}

    public static List<Entry> inSpanish() {
        var document = new SpanishDocument(JsonMapper.shared(), SheetJsons.create(), Clock.systemUTC());
        return document.read(document.list());
    }
}
