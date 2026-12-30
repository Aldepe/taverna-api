package io.github.aldepe.taverna.catalogue.domain;

import java.net.URI;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/** A book with an open licence. The contents are how many entries of each kind it had when it was added to the list. */
public record Book(
        String id,
        String title,
        String publisher,
        String authors,
        List<String> licences,
        URI address,
        Map<EntryKind, Integer> contents) {

    public Book {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(title, "title");
        Objects.requireNonNull(publisher, "publisher");
        Objects.requireNonNull(authors, "authors");
        Objects.requireNonNull(address, "address");
        licences = List.copyOf(licences);
        contents = Map.copyOf(contents);
    }

    public SourceId source() {
        return new SourceId(EntrySource.OPEN5E, id);
    }
}
