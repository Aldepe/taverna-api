package io.github.aldepe.taverna.live.infrastructure;

import io.github.aldepe.taverna.live.Listener;
import io.github.aldepe.taverna.live.Listeners;
import io.github.aldepe.taverna.live.application.MessengerPort;
import io.github.aldepe.taverna.live.application.Presence;
import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.CampaignId;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;

@Component
class PresentListeners implements Listeners {

    private final Presence presence;
    private final MessengerPort messenger;
    private final InOrder inOrder;

    PresentListeners(Presence presence, MessengerPort messenger, InOrder inOrder) {
        this.presence = presence;
        this.messenger = messenger;
        this.inOrder = inOrder;
    }

    @Override
    public Set<AccountId> here(CampaignId campaign) {
        return presence.in(campaign).stream().map(Listener::account).collect(Collectors.toUnmodifiableSet());
    }

    @Override
    public void tell(CampaignId campaign, Function<Listener, Optional<?>> message) {
        inOrder.afterCommit(() -> presence.in(campaign)
                .forEach(listener -> message.apply(listener).ifPresent(it -> messenger.send(listener, it))));
    }
}
