package io.github.aldepe.taverna.live.application;

import io.github.aldepe.taverna.campaigns.CampaignSeats;
import io.github.aldepe.taverna.campaigns.Seat;
import io.github.aldepe.taverna.identity.AccountDirectory;
import io.github.aldepe.taverna.live.application.MessengerPort.Person;
import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.shared.UseCase;

/** The whole list each time, because it is short and then nobody can end up with a wrong one. */
@UseCase
public class TellWhoIsHere {

    private final CampaignSeats seats;
    private final AccountDirectory accounts;
    private final Presence presence;
    private final MessengerPort messenger;

    public TellWhoIsHere(CampaignSeats seats, AccountDirectory accounts, Presence presence, MessengerPort messenger) {
        this.seats = seats;
        this.accounts = accounts;
        this.presence = presence;
        this.messenger = messenger;
    }

    public void execute(CampaignId campaign) {
        var listeners = presence.in(campaign);
        if (listeners.isEmpty()) {
            return;
        }
        var everybody = seats.in(campaign);
        var names = accounts.namesOf(everybody.stream().map(Seat::account).toList());
        var people = everybody.stream()
                .map(seat -> new Person(
                        seat.account(), names.get(seat.account()), seat.dm(), presence.isIn(campaign, seat.account())))
                .toList();
        listeners.forEach(listener -> messenger.tellWhoIsHere(listener, people));
    }
}
