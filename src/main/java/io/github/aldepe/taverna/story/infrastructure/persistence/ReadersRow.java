package io.github.aldepe.taverna.story.infrastructure.persistence;

import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.story.domain.Readers;
import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import java.time.Instant;
import java.util.Collection;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

/** What fits in the row. The players it has been shown to, when they are not all of them, have their own table. */
@Embeddable
record ReadersRow(
        @Column(name = "shown_to_all", nullable = false) boolean shownToAll,

        @Column(name = "shown_at") Instant shownAt) {

    static ReadersRow of(Readers readers) {
        return new ReadersRow(readers.everybody(), readers.since().orElse(null));
    }

    Readers toReaders(Collection<UUID> some) {
        return new Readers(
                shownToAll,
                some.stream().map(AccountId::new).collect(Collectors.toSet()),
                Optional.ofNullable(shownAt));
    }
}
