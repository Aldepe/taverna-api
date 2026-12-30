package io.github.aldepe.taverna.catalogue.application;

import io.github.aldepe.taverna.catalogue.domain.Book;
import java.util.List;

/** The books with an open licence that can be brought here. */
public interface BookshopPort {

    /** None, when this server has been told not to ask anybody. */
    List<Book> all();
}
