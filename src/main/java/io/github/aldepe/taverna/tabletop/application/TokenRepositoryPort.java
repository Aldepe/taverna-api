package io.github.aldepe.taverna.tabletop.application;

import io.github.aldepe.taverna.tabletop.domain.CreatureId;
import io.github.aldepe.taverna.tabletop.domain.MapId;
import io.github.aldepe.taverna.tabletop.domain.Token;
import io.github.aldepe.taverna.tabletop.domain.TokenId;
import java.util.List;
import java.util.Optional;

/** Each token comes with its creature, but what is saved here is only the token. */
public interface TokenRepositoryPort {

    Optional<Token> find(TokenId id);

    List<Token> on(MapId map);

    /** On any map. */
    List<Token> of(CreatureId creature);

    int count(MapId map);

    void add(Token token);

    /** Gives it back with its new version. */
    Token save(Token token);

    void delete(TokenId id);
}
