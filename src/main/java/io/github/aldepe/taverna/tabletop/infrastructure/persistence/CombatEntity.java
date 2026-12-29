package io.github.aldepe.taverna.tabletop.infrastructure.persistence;

import io.github.aldepe.taverna.tabletop.domain.Combat;
import io.github.aldepe.taverna.tabletop.domain.MapId;
import io.github.aldepe.taverna.tabletop.domain.Token;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OrderColumn;
import jakarta.persistence.Table;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Entity
@Table(name = "combat")
class CombatEntity {

    @Id
    @Column(name = "map_id")
    private UUID mapId;

    @ElementCollection
    @CollectionTable(name = "fighter", joinColumns = @JoinColumn(name = "map_id"))
    @OrderColumn(name = "place")
    private List<FighterRow> fighters = new ArrayList<>();

    @ElementCollection
    @CollectionTable(name = "combat_turn", joinColumns = @JoinColumn(name = "map_id"))
    @OrderColumn(name = "place")
    private List<TurnRow> turns = new ArrayList<>();

    /** For Hibernate. */
    protected CombatEntity() {}

    CombatEntity(MapId map) {
        this.mapId = map.value();
    }

    void edit(Combat combat) {
        replace(fighters, combat.fighters().stream().map(FighterRow::of).toList());
        replace(turns, combat.turns().stream().map(TurnRow::of).toList());
    }

    /** Only the places where there is something else are written again. */
    private static <T> void replace(List<T> before, List<T> after) {
        for (var i = 0; i < after.size(); i++) {
            if (i >= before.size()) {
                before.add(after.get(i));
            } else if (!before.get(i).equals(after.get(i))) {
                before.set(i, after.get(i));
            }
        }
        before.subList(after.size(), before.size()).clear();
    }

    List<UUID> tokens() {
        return fighters.stream().map(FighterRow::tokenId).toList();
    }

    Combat toCombat(Map<UUID, Token> tokens) {
        return new Combat(
                new MapId(mapId),
                fighters.stream()
                        .map(row -> row.toFighter(tokens.get(row.tokenId())))
                        .toList(),
                turns.stream().map(TurnRow::toTurn).toList());
    }
}
