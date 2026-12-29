package io.github.aldepe.taverna.platform;

import java.util.List;

/**
 * What travels through the WebSocket has to be in the contract too, and nothing in the requests mentions it. Each module
 * says here which are its types: either one of them, or a family, which is an interface with its {@code JsonSubTypes}.
 */
public record LiveTypes(List<Class<?>> types) {

    public LiveTypes {
        types = List.copyOf(types);
    }

    public static LiveTypes of(Class<?>... types) {
        return new LiveTypes(List.of(types));
    }
}
