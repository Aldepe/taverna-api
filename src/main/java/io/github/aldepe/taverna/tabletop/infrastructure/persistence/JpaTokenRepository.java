package io.github.aldepe.taverna.tabletop.infrastructure.persistence;

import io.github.aldepe.taverna.shared.CreatureId;
import io.github.aldepe.taverna.shared.ImageId;
import io.github.aldepe.taverna.shared.MapId;
import io.github.aldepe.taverna.shared.TokenId;
import io.github.aldepe.taverna.tabletop.application.TokenRepositoryPort;
import io.github.aldepe.taverna.tabletop.domain.Token;
import jakarta.persistence.EntityManager;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Repository;

@Repository
class JpaTokenRepository implements TokenRepositoryPort {

    private final TokenJpaRepository tokens;
    private final UnderTheFog underTheFog;
    private final EntityManager entities;

    JpaTokenRepository(TokenJpaRepository tokens, UnderTheFog underTheFog, EntityManager entities) {
        this.tokens = tokens;
        this.underTheFog = underTheFog;
        this.entities = entities;
    }

    @Override
    public Optional<Token> find(TokenId id) {
        return tokens.findById(id.value()).map(this::toToken);
    }

    @Override
    public List<Token> on(MapId map) {
        return underTheFog.tokens(tokens.findOn(map.value()));
    }

    @Override
    public List<Token> of(CreatureId creature) {
        return underTheFog.tokens(tokens.findOf(creature.value()));
    }

    @Override
    public List<Token> onTableWith(ImageId image) {
        return underTheFog.tokens(tokens.findOnTableWith(image.value()));
    }

    @Override
    public int count(MapId map) {
        return tokens.countByMapId(map.value());
    }

    @Override
    public void add(Token token) {
        var creature = entities.getReference(
                CreatureEntity.class, token.creature().id().value());
        entities.persist(new TokenEntity(token, creature));
    }

    @Override
    public Token save(Token token) {
        var saved = tokens.findById(token.id().value()).orElseThrow();
        saved.edit(token);
        // Now, because whoever hears about the change needs the new version.
        entities.flush();
        return toToken(saved);
    }

    @Override
    public void delete(TokenId id) {
        tokens.deleteDirectly(id.value());
    }

    private Token toToken(TokenEntity row) {
        return underTheFog.tokens(List.of(row)).getFirst();
    }
}
