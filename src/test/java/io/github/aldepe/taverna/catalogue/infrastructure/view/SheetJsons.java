package io.github.aldepe.taverna.catalogue.infrastructure.view;

import tools.jackson.databind.json.JsonMapper;

/** For the tests that do not start the server. */
public final class SheetJsons {

    private SheetJsons() {}

    public static SheetJson create() {
        return new SheetJson(JsonMapper.shared());
    }
}
