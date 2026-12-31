package io.github.aldepe.taverna.live.application;

import io.github.aldepe.taverna.identity.AccountDirectory;
import io.github.aldepe.taverna.live.Announcements;
import io.github.aldepe.taverna.live.Listener;
import io.github.aldepe.taverna.live.application.Presence.Guest;
import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.shared.UseCase;
import java.time.Instant;
import java.util.List;

@UseCase
public class Announce implements Announcements {

    private final Presence presence;
    private final MessengerPort messenger;
    private final AccountDirectory accounts;

    public Announce(Presence presence, MessengerPort messenger, AccountDirectory accounts) {
        this.presence = presence;
        this.messenger = messenger;
        this.accounts = accounts;
    }

    @Override
    public void closing(Instant at, boolean comesBack) {
        presence.everywhere().stream()
                .map(Guest::listener)
                .forEach(listener -> messenger.tellThatItCloses(listener, at, comesBack));
    }

    @Override
    public void lookAgain(CampaignId campaign) {
        presence.in(campaign).forEach(messenger::tellToLookAgain);
    }

    @Override
    public List<String> whoIsInside() {
        var people = presence.everywhere().stream()
                .map(Guest::listener)
                .map(Listener::account)
                .distinct()
                .toList();
        return accounts.namesOf(people).values().stream().sorted().toList();
    }
}
