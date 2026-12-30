package io.github.aldepe.taverna.catalogue.domain;

import java.util.Objects;

/** One of the sources, and which of its books when it has several. */
public record SourceId(EntrySource source, String book) {

    public SourceId {
        Objects.requireNonNull(source, "source");
        Objects.requireNonNull(book, "book");
    }

    public static SourceId of(EntrySource source) {
        return new SourceId(source, "");
    }

    @Override
    public String toString() {
        return book.isEmpty() ? source.toString() : source + "/" + book;
    }
}
