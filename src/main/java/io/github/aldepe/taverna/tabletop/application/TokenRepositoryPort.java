package io.github.aldepe.taverna.tabletop.application;

import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.tabletop.domain.MapId;
import io.github.aldepe.taverna.tabletop.domain.Token;
import io.github.aldepe.taverna.tabletop.domain.TokenId;
import java.util.List;
import java.util.Optional;

public interface TokenRepositoryPort {

    Optional<Token> find(TokenId id);

    List<Token> on(MapId map);

    /** On any map of the campaign. */
    List<Token> of(CampaignId campaign, AccountId owner);

    int count(MapId map);

    void add(Token token);

    /** Gives it back with its new version. */
    Token save(Token token);

    void delete(TokenId id);
}
