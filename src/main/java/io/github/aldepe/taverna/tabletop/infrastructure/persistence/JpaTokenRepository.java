package io.github.aldepe.taverna.tabletop.infrastructure.persistence;

import io.github.aldepe.taverna.tabletop.application.TokenRepositoryPort;
import io.github.aldepe.taverna.tabletop.domain.CreatureId;
import io.github.aldepe.taverna.tabletop.domain.MapId;
import io.github.aldepe.taverna.tabletop.domain.Token;
import io.github.aldepe.taverna.tabletop.domain.TokenId;
import jakarta.persistence.EntityManager;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Repository;

@Repository
class JpaTokenRepository implements TokenRepositoryPort {

    private final TokenJpaRepository tokens;
    private final EntityManager entities;

    JpaTokenRepository(TokenJpaRepository tokens, EntityManager entities) {
        this.tokens = tokens;
        this.entities = entities;
    }

    @Override
    public Optional<Token> find(TokenId id) {
        return tokens.findById(id.value()).map(TokenEntity::toToken);
    }

    @Override
    public List<Token> on(MapId map) {
        return toTokens(tokens.findOn(map.value()));
    }

    @Override
    public List<Token> of(CreatureId creature) {
        return toTokens(tokens.findOf(creature.value()));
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
        return saved.toToken();
    }

    @Override
    public void delete(TokenId id) {
        tokens.deleteDirectly(id.value());
    }

    private static List<Token> toTokens(List<TokenEntity> rows) {
        return rows.stream().map(TokenEntity::toToken).toList();
    }
}
