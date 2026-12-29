package io.github.aldepe.taverna.live.application;

import io.github.aldepe.taverna.live.Listener;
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

    private record Place(CampaignId campaign, Listener listener) {}

    private final Map<String, Place> places = new HashMap<>();

    /** Gives back the campaign it was in before, if it was in another one. */
    public synchronized Optional<CampaignId> enter(CampaignId campaign, Listener listener) {
        var before = places.put(listener.device(), new Place(campaign, listener));
        return Optional.ofNullable(before).map(Place::campaign).filter(Predicate.not(campaign::equals));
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
