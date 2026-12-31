package io.github.aldepe.taverna.tabletop.infrastructure.persistence;

import io.github.aldepe.taverna.platform.WithTransaction;
import java.util.HashSet;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.springframework.stereotype.Component;

/**
 * Hibernate remembers the fog that it has read, but not that a map has none, and most of them have none. Moving a token
 * asks for it four times, while everybody else in the campaign waits for their turn.
 */
@Component
class FogRows {

    private final FogJpaRepository fogs;

    FogRows(FogJpaRepository fogs) {
        this.fogs = fogs;
    }

    /** The maps that have no fog, as far as this transaction knows. */
    private record Clear(Set<UUID> maps) {

        static Clear known() {
            return WithTransaction.shared(Clear.class, () -> new Clear(new HashSet<>()));
        }
    }

    Optional<FogEntity> find(UUID map) {
        var clear = Clear.known().maps();
        if (clear.contains(map)) {
            return Optional.empty();
        }
        var row = fogs.findById(map);
        if (row.isEmpty()) {
            clear.add(map);
        }
        return row;
    }

    void add(UUID map, FogEntity row) {
        Clear.known().maps().remove(map);
        fogs.save(row);
    }

    void delete(UUID map) {
        fogs.deleteById(map);
    }

    void forget(UUID campaign, UUID player) {
        fogs.forget(campaign, player);
    }
}
