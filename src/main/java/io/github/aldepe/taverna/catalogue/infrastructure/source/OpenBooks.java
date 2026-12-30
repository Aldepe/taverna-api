package io.github.aldepe.taverna.catalogue.infrastructure.source;

import io.github.aldepe.taverna.catalogue.application.BookshopPort;
import io.github.aldepe.taverna.catalogue.application.ContentProviderPort;
import io.github.aldepe.taverna.catalogue.domain.Book;
import io.github.aldepe.taverna.catalogue.domain.SourceId;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.URI;
import java.time.Clock;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.springframework.core.io.ClassPathResource;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

/** The list of books is part of the application, and what is in them is asked for when somebody wants one. */
final class OpenBooks implements BookshopPort {

    private static final String FOLDER = "catalogue/open5e/";

    private final Optional<Courier> courier;
    private final SpanishDocument document;
    private final Clock clock;
    private final List<Book> books;
    private final Map<String, Unwritten> unwritten;

    /** Without an address, there are none. */
    OpenBooks(Optional<URI> address, SpanishDocument document, JsonMapper mapper, Clock clock) {
        this.courier = address.map(it -> new Courier(it, mapper));
        this.document = document;
        this.clock = clock;
        this.books = read(mapper, "books.json", new TypeReference<>() {});
        this.unwritten = read(mapper, "unwritten.json", new TypeReference<>() {});
    }

    private static <T> T read(JsonMapper mapper, String file, TypeReference<T> type) {
        try (var content = new ClassPathResource(FOLDER + file).getInputStream()) {
            return mapper.readValue(content, type);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    @Override
    public List<Book> all() {
        return courier.isPresent() ? books : List.of();
    }

    Optional<ContentProviderPort> provider(SourceId source) {
        return courier.flatMap(asked -> books.stream()
                .filter(book -> book.source().equals(source))
                .findFirst()
                .map(book -> new OpenBook(book, asked, clock, unwritten, document.spellsByTheirNameInEnglish())));
    }
}
