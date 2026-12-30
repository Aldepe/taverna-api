package io.github.aldepe.taverna.heroes.application;

import io.github.aldepe.taverna.campaigns.CampaignSeats;
import io.github.aldepe.taverna.campaigns.Seat;
import io.github.aldepe.taverna.heroes.domain.Companion;
import io.github.aldepe.taverna.heroes.domain.Hero;
import io.github.aldepe.taverna.heroes.domain.HeroEvent.HeroChanged;
import io.github.aldepe.taverna.heroes.domain.OpenHero;
import io.github.aldepe.taverna.heroes.domain.Reckoning;
import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.shared.Helper;
import java.util.List;
import java.util.Optional;

/** Works out the numbers of a character and tells them. It does not touch the table, so the table can use it. */
@Helper
final class HeroNotes {

    private final CampaignSeats seats;
    private final HeroRepositoryPort heroes;
    private final Rulebooks rulebooks;
    private final HeroEventsPort events;

    HeroNotes(CampaignSeats seats, HeroRepositoryPort heroes, Rulebooks rulebooks, HeroEventsPort events) {
        this.seats = seats;
        this.heroes = heroes;
        this.rulebooks = rulebooks;
        this.events = events;
    }

    /** What the DM of a campaign has written is for its characters too. */
    AccountId dmOf(CampaignId campaign) {
        return seats.in(campaign).stream()
                .filter(Seat::dm)
                .map(Seat::account)
                .findFirst()
                .orElseThrow();
    }

    Reckoning reckon(Hero hero, int exhaustion) {
        return rulebooks.reckon(hero.build(), hero.play(), hero.granted(), exhaustion, dmOf(hero.campaign()));
    }

    /** A sheet at some moment, and who had it then. */
    record Moment(Hero hero, Optional<AccountId> owner, Reckoning sheet) {

        private OpenHero with(List<Companion> companions) {
            return new OpenHero(hero, sheet, owner, companions);
        }
    }

    /** Without a before it is new, or there is somebody else with them now. */
    void tell(Optional<Moment> before, Moment now) {
        var hero = now.hero();
        var companions = heroes.companionsIn(hero.campaign()).stream()
                .filter(it -> it.hero().equals(hero.id()))
                .toList();
        events.publish(new HeroChanged(before.map(it -> it.with(companions)), now.with(companions)));
    }
}
