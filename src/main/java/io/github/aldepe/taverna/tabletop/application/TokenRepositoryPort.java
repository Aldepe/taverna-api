package io.github.aldepe.taverna.tabletop.application;

import io.github.aldepe.taverna.shared.CreatureId;
import io.github.aldepe.taverna.shared.ImageId;
import io.github.aldepe.taverna.shared.MapId;
import io.github.aldepe.taverna.shared.TokenId;
import io.github.aldepe.taverna.tabletop.domain.Token;
import java.util.List;
import java.util.Optional;

/**
 * Each token comes with its creature, and it knows who sees the place where it is. What is saved here is only the token.
 */
public interface TokenRepositoryPort {

    Optional<Token> find(TokenId id);

    List<Token> on(MapId map);

    /** On any map. */
    List<Token> of(CreatureId creature);

    /** Of the ones that are on the table of a campaign, the ones that have this image. */
    List<Token> onTableWith(ImageId image);

    int count(MapId map);

    void add(Token token);

    /** Gives it back with its new version. */
    Token save(Token token);

    void delete(TokenId id);
}
