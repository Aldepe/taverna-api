package io.github.aldepe.taverna.archive.application;

import java.util.function.BiConsumer;

/**
 * Where the rows of a campaign come from, one by one. All of them together would be in the memory twice while they are
 * being written.
 */
@FunctionalInterface
public interface RowSource {

    /** Gives the table and the row, which is a JSON object. If something is wrong, it may only know at the end. */
    void forEach(BiConsumer<String, String> what);
}
