package io.github.aldepe.taverna.tabletop.infrastructure.persistence;

import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.ImageId;
import io.github.aldepe.taverna.tabletop.domain.MapId;
import io.github.aldepe.taverna.tabletop.domain.Point;
import io.github.aldepe.taverna.tabletop.domain.Token;
import io.github.aldepe.taverna.tabletop.domain.TokenId;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.util.Optional;
import java.util.UUID;

@Entity
@Table(name = "token")
class TokenEntity {

    @Id
    private UUID id;

    @Column(name = "map_id", nullable = false, updatable = false)
    private UUID mapId;

    @Column(nullable = false)
    private String name;

    @Column(name = "image_id")
    private UUID imageId;

    @Column(nullable = false)
    private double x;

    @Column(nullable = false)
    private double y;

    @Column(nullable = false)
    private double size;

    @Column(nullable = false)
    private int rotation;

    @Column(name = "owner_id")
    private UUID ownerId;

    @Column(nullable = false)
    private boolean hidden;

    @Version
    private int version;

    /** For Hibernate. */
    protected TokenEntity() {}

    TokenEntity(Token token) {
        this.id = token.id().value();
        this.mapId = token.map().value();
        edit(token);
    }

    final void edit(Token token) {
        this.name = token.name();
        this.imageId = token.image().map(ImageId::value).orElse(null);
        this.x = token.at().x();
        this.y = token.at().y();
        this.size = token.size();
        this.rotation = token.rotation();
        this.ownerId = token.owner().map(AccountId::value).orElse(null);
        this.hidden = token.hidden();
    }

    Token toToken() {
        return new Token(
                new TokenId(id),
                new MapId(mapId),
                name,
                Optional.ofNullable(imageId).map(ImageId::new),
                new Point(x, y),
                size,
                rotation,
                Optional.ofNullable(ownerId).map(AccountId::new),
                hidden,
                version);
    }
}
