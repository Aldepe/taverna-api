package io.github.aldepe.taverna.tabletop.application;

import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.tabletop.domain.OpenMap;
import io.github.aldepe.taverna.tabletop.domain.Token;
import io.github.aldepe.taverna.tabletop.domain.TokenId;
import io.github.aldepe.taverna.tabletop.domain.Viewer;
import java.util.List;
import java.util.Optional;

/** Which tokens are in somebody's hand. It is only true while people play, so nobody saves it. */
public interface HandsPort {

    /** The same person can be at the table with two devices, and each one is another hand. */
    record Hand(AccountId account, String device) {}

    /** The map and the token are how they were when it was taken, or how somebody has said later that they are. */
    record Held(OpenMap map, Token token, Hand hand, Viewer holder) {}

    /** Says no when another hand has it. */
    boolean take(Held token);

    /** This hand says that it still has it. If that is true, it lasts longer, and here is what it has. */
    Optional<Held> stillHas(Hand hand, TokenId token);

    Optional<Held> holding(TokenId token);

    List<Held> in(CampaignId campaign);

    /** Only if it is still in that hand. */
    void update(Held token);

    void letGo(TokenId token);

    /** Everything that this device had. */
    List<Held> letGoOf(String device);
}
