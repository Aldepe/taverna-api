package io.github.aldepe.taverna.encounters.application;

import io.github.aldepe.taverna.campaigns.CampaignSeats;
import io.github.aldepe.taverna.catalogue.Catalogue;
import io.github.aldepe.taverna.encounters.application.Prepared.PreparedEnemy;
import io.github.aldepe.taverna.encounters.domain.Encounter;
import io.github.aldepe.taverna.encounters.domain.Enemy;
import io.github.aldepe.taverna.encounters.domain.Party;
import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.shared.Helper;
import io.github.aldepe.taverna.shared.PageId;
import io.github.aldepe.taverna.story.Encounters;
import java.util.function.UnaryOperator;

/** Where every use case of an encounter begins and ends. Only the DM gets here. */
@Helper
final class Preparations {

    private final CampaignSeats seats;
    private final Encounters pages;
    private final Catalogue catalogue;
    private final EncounterRepositoryPort encounters;
    private final EncounterEventsPort events;

    Preparations(
            CampaignSeats seats,
            Encounters pages,
            Catalogue catalogue,
            EncounterRepositoryPort encounters,
            EncounterEventsPort events) {
        this.seats = seats;
        this.pages = pages;
        this.catalogue = catalogue;
        this.encounters = encounters;
        this.events = events;
    }

    Prepared read(CampaignId campaign, AccountId who, PageId page) {
        seats.asDm(campaign, who);
        return prepared(find(campaign, page).on(pages.mapOf(campaign, page)), who);
    }

    /** The changes of a campaign wait for each other, and this only is saved and told if it changes something. */
    void change(CampaignId campaign, AccountId who, PageId page, UnaryOperator<Encounter> how) {
        var map = pages.hold(campaign, page, who);
        var before = find(campaign, page).on(map);
        var after = how.apply(before);
        if (!after.equals(before)) {
            encounters.save(after);
            events.changed(prepared(after, who));
        }
    }

    private Encounter find(CampaignId campaign, PageId page) {
        return encounters.find(page).orElseGet(() -> Encounter.empty(page, campaign, usualParty(campaign)));
    }

    private Party usualParty(CampaignId campaign) {
        return encounters
                .lastParty(campaign)
                .orElseGet(() -> Party.of((int)
                        seats.in(campaign).stream().filter(seat -> !seat.dm()).count()));
    }

    private Prepared prepared(Encounter encounter, AccountId dm) {
        return new Prepared(
                encounter,
                encounter.enemies().stream()
                        .map(enemy -> prepared(encounter, enemy, dm))
                        .toList());
    }

    PreparedEnemy prepared(Encounter encounter, Enemy enemy, AccountId dm) {
        var fighter = catalogue.fighter(enemy.monster(), dm);
        var face = enemy.person()
                .flatMap(person -> pages.person(encounter.campaign(), person).face())
                .or(() -> fighter.card().face());
        return new PreparedEnemy(enemy, fighter, face);
    }
}
