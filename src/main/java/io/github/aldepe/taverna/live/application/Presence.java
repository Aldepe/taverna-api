package io.github.aldepe.taverna.live.application;

import io.github.aldepe.taverna.live.Listener;
import io.github.aldepe.taverna.live.WhoIsHere.Comfort;
import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.CampaignId;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Predicate;

/**
 * Who is where. A device is in one campaign at most.
 *
 * <p>It lives in memory because there is only one server. With several, it would have to be in a place they share.
 */
public final class Presence {

    /** Somebody with a device, and how it goes for them when they have said it. */
    public record Guest(Listener listener, Optional<Comfort> comfort) {}

    private record Place(CampaignId campaign, Guest guest) {

        Listener listener() {
            return guest.listener();
        }
    }

    private final Map<String, Place> places = new HashMap<>();

    /** Gives back the campaign it was in before, if it was in another one. */
    public synchronized Optional<CampaignId> enter(CampaignId campaign, Listener listener) {
        var before = places.put(listener.device(), new Place(campaign, new Guest(listener, Optional.empty())));
        return Optional.ofNullable(before).map(Place::campaign).filter(Predicate.not(campaign::equals));
    }

    /** Whoever is not in any campaign has nothing to say. */
    public synchronized void feels(String device, Comfort comfort) {
        places.computeIfPresent(
                device, (id, place) -> new Place(place.campaign(), new Guest(place.listener(), Optional.of(comfort))));
    }

    public synchronized List<Guest> everywhere() {
        return places.values().stream().map(Place::guest).toList();
    }

    /** Gives back where it was. */
    public synchronized Optional<CampaignId> leave(String device) {
        return Optional.ofNullable(places.remove(device)).map(Place::campaign);
    }

    /** Whoever the condition says, and they are not there any more. */
    public synchronized List<Listener> takeOut(CampaignId campaign, Predicate<Listener> who) {
        var out = in(campaign).stream().filter(who).toList();
        out.forEach(listener -> places.remove(listener.device()));
        return out;
    }

    public synchronized List<Listener> in(CampaignId campaign) {
        return places.values().stream()
                .filter(place -> place.campaign().equals(campaign))
                .map(Place::listener)
                .toList();
    }

    public boolean isIn(CampaignId campaign, AccountId account) {
        return in(campaign).stream().anyMatch(listener -> listener.account().equals(account));
    }
}
