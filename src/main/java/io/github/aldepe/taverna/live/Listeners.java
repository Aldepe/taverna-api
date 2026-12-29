package io.github.aldepe.taverna.live;

import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.CampaignId;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;

/** Everybody who has a campaign open now. */
public interface Listeners {

    Set<AccountId> here(CampaignId campaign);

    /**
     * Each one gets what the function says for them, or nothing. There is no way of sending the same to all without
     * thinking about it, because what a player must not know would end up in there one day.
     *
     * <p>It waits until the transaction has ended well, and everybody gets everything in the same order.
     */
    void tell(CampaignId campaign, Function<Listener, Optional<?>> message);
}
