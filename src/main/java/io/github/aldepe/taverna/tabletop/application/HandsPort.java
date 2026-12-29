package io.github.aldepe.taverna.tabletop.application;

import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.tabletop.domain.OpenMap;
import io.github.aldepe.taverna.tabletop.domain.Token;
import io.github.aldepe.taverna.tabletop.domain.TokenId;
import java.util.List;
import java.util.Optional;

/** Which tokens are in somebody's hand. It is only true while people play, so nobody saves it. */
public interface HandsPort {

    /** The same person can be at the table with two devices, and each one is another hand. */
    record Hand(AccountId account, String device) {}

    record Held(OpenMap map, Token token, Hand hand) {}

    /** Says no when another hand has it. Taking again what one already has only makes it last longer. */
    boolean take(Held token);

    Optional<Held> holding(TokenId token);

    void letGo(TokenId token);

    /** Everything that this device had. */
    List<Held> letGoOf(String device);
}
