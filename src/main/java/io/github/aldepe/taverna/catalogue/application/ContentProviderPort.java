package io.github.aldepe.taverna.catalogue.application;

import io.github.aldepe.taverna.catalogue.domain.Entry;
import io.github.aldepe.taverna.catalogue.domain.EntryKind;
import io.github.aldepe.taverna.catalogue.domain.Source;
import io.github.aldepe.taverna.catalogue.domain.SourceState.Trouble;
import java.util.List;
import java.util.Optional;

/**
 * Somewhere where there are monsters, spells and rules that can be used. Each one has its own way of writing them, and
 * nobody else has to know it.
 */
public interface ContentProviderPort {

    Source source();

    /** Something that changes when its contents do, if there is a way to know it without reading all of them. */
    Optional<String> edition();

    /** Everything that it has, without getting it. */
    List<Reference> list();

    List<Entry> read(List<Reference> which);

    /** Its own name for something that it has. */
    record Reference(EntryKind kind, String id) {}

    /** It has not been possible, and this is why. */
    class ProviderException extends RuntimeException {

        private static final long serialVersionUID = 1L;

        private final Trouble trouble;

        public ProviderException(Trouble trouble, String message, Throwable cause) {
            super(message, cause);
            this.trouble = trouble;
        }

        public Trouble trouble() {
            return trouble;
        }
    }
}
