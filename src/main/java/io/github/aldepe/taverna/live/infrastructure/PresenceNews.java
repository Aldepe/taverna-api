package io.github.aldepe.taverna.live.infrastructure;

import io.github.aldepe.taverna.campaigns.CampaignChanges;
import io.github.aldepe.taverna.live.Listener;
import io.github.aldepe.taverna.live.application.MessengerPort;
import io.github.aldepe.taverna.live.application.Presence;
import io.github.aldepe.taverna.live.application.TellWhoIsHere;
import io.github.aldepe.taverna.platform.WithTransaction;
import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.CampaignId;
import jakarta.annotation.PreDestroy;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Predicate;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/** Tells who is here each time that somebody comes or goes. One list after the other, so the last one is the good one. */
@Component
public class PresenceNews implements CampaignChanges {

    private static final Logger LOG = LoggerFactory.getLogger(PresenceNews.class);

    private final Presence presence;
    private final MessengerPort messenger;
    private final TellWhoIsHere tellWhoIsHere;
    private final ExecutorService oneByOne = Executors.newSingleThreadExecutor(
            Thread.ofPlatform().name("presence").daemon().factory());

    PresenceNews(Presence presence, MessengerPort messenger, TellWhoIsHere tellWhoIsHere) {
        this.presence = presence;
        this.messenger = messenger;
        this.tellWhoIsHere = tellWhoIsHere;
    }

    public void changedIn(CampaignId campaign) {
        oneByOne.execute(() -> {
            try {
                tellWhoIsHere.execute(campaign);
            } catch (RuntimeException error) {
                LOG.warn("The people of a campaign do not know who is here", error);
            }
        });
    }

    @Override
    public void joined(CampaignId campaign, AccountId account) {
        WithTransaction.afterCommit(() -> changedIn(campaign));
    }

    @Override
    public void left(CampaignId campaign, AccountId account) {
        WithTransaction.afterCommit(() -> {
            takeOut(campaign, listener -> listener.account().equals(account));
            changedIn(campaign);
        });
    }

    @Override
    public void deleted(CampaignId campaign) {
        WithTransaction.afterCommit(() -> takeOut(campaign, listener -> true));
    }

    private void takeOut(CampaignId campaign, Predicate<Listener> who) {
        presence.takeOut(campaign, who).forEach(messenger::tellThatTheyAreOut);
    }

    @PreDestroy
    void close() {
        oneByOne.shutdownNow();
    }
}
