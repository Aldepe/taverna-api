package io.github.aldepe.taverna.tabletop.infrastructure.persistence;

import io.github.aldepe.taverna.shared.MapId;
import io.github.aldepe.taverna.shared.TokenId;
import io.github.aldepe.taverna.tabletop.domain.Point;
import io.github.aldepe.taverna.tabletop.domain.Token;
import io.github.aldepe.taverna.tabletop.domain.Witnesses;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.util.UUID;

@Entity
@Table(name = "token")
class TokenEntity {

    @Id
    private UUID id;

    @Column(name = "map_id", nullable = false, updatable = false)
    private UUID mapId;

    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "creature_id", updatable = false)
    private CreatureEntity creature;

    @Column(nullable = false)
    private double x;

    @Column(nullable = false)
    private double y;

    @Column(nullable = false)
    private int rotation;

    @Column(nullable = false)
    private boolean hidden;

    /** It does not change with its creature. */
    @Version
    private int version;

    /** For Hibernate. */
    protected TokenEntity() {}

    TokenEntity(Token token, CreatureEntity creature) {
        this.id = token.id().value();
        this.mapId = token.map().value();
        this.creature = creature;
        edit(token);
    }

    final void edit(Token token) {
        this.x = token.at().x();
        this.y = token.at().y();
        this.rotation = token.rotation();
        this.hidden = token.hidden();
    }

    UUID mapId() {
        return mapId;
    }

    Point at() {
        return new Point(x, y);
    }

    Token toToken(Witnesses whoSeesIt) {
        return new Token(
                new TokenId(id), new MapId(mapId), creature.toCreature(), at(), rotation, hidden, whoSeesIt, version);
    }
}
