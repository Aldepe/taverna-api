package io.github.aldepe.taverna.encounters.application;

import io.github.aldepe.taverna.campaigns.CampaignSeats;
import io.github.aldepe.taverna.catalogue.Catalogue;
import io.github.aldepe.taverna.catalogue.Catalogue.Fighter;
import io.github.aldepe.taverna.encounters.application.Prepared.PreparedEnemy;
import io.github.aldepe.taverna.encounters.domain.EncounterProblem;
import io.github.aldepe.taverna.encounters.domain.Enemy;
import io.github.aldepe.taverna.encounters.domain.EnemyId;
import io.github.aldepe.taverna.encounters.domain.Spot;
import io.github.aldepe.taverna.images.ImageLibrary;
import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.shared.EntryId;
import io.github.aldepe.taverna.shared.ImageId;
import io.github.aldepe.taverna.shared.MapId;
import io.github.aldepe.taverna.shared.PageId;
import io.github.aldepe.taverna.shared.Power;
import io.github.aldepe.taverna.shared.RefusedException;
import io.github.aldepe.taverna.shared.UseCase;
import io.github.aldepe.taverna.story.Encounters;
import io.github.aldepe.taverna.tabletop.Battlefield;
import io.github.aldepe.taverna.tabletop.Battlefield.Newcomer;
import java.time.Clock;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Puts on the map the enemies of an encounter, or anybody who had not been invited. Each one takes their numbers. */
@UseCase
public class BringEnemies {

    private final CampaignSeats seats;
    private final Preparations preparations;
    private final Encounters pages;
    private final Catalogue catalogue;
    private final ImageLibrary images;
    private final Battlefield battlefield;
    private final Clock clock;

    BringEnemies(
            CampaignSeats seats,
            Preparations preparations,
            Encounters pages,
            Catalogue catalogue,
            ImageLibrary images,
            Battlefield battlefield,
            Clock clock) {
        this.seats = seats;
        this.preparations = preparations;
        this.pages = pages;
        this.catalogue = catalogue;
        this.images = images;
        this.battlefield = battlefield;
        this.clock = clock;
    }

    /** The web chooses the token, so sending it twice, because the first answer got lost, brings each one only once. */
    public record Arrival<T>(UUID token, T who, Spot at) {}

    /** The ones of an encounter. The web says where, because it knows where there is room. */
    public void fromEncounter(
            CampaignId campaign,
            AccountId who,
            PageId encounter,
            MapId map,
            List<Arrival<EnemyId>> arrivals,
            boolean hidden) {
        var prepared = preparations.read(campaign, who, encounter);
        var inLair = prepared.encounter().inLair();
        battlefield.put(
                campaign,
                map,
                who,
                arrivals.stream()
                        .map(it -> newcomer(campaign, it, find(prepared, it.who()), inLair))
                        .toList(),
                hidden);
        preparations.change(campaign, who, encounter, it -> it.begun(clock.instant()));
    }

    private static PreparedEnemy find(Prepared encounter, EnemyId id) {
        return encounter.enemies().stream()
                .filter(each -> each.enemy().id().equals(id))
                .findFirst()
                .orElseThrow(() -> new RefusedException(EncounterProblem.ENEMY_NOT_FOUND));
    }

    /** Straight from the bestiary. */
    public void fromBestiary(
            CampaignId campaign, AccountId who, MapId map, List<Arrival<EntryId>> arrivals, boolean hidden) {
        seats.asDm(campaign, who);
        battlefield.put(
                campaign,
                map,
                who,
                arrivals.stream()
                        .map(it -> {
                            var fighter = catalogue.fighter(it.who(), who);
                            return newcomer(campaign, it, alone(fighter, Optional.empty()), false);
                        })
                        .toList(),
                hidden);
    }

    /** Somebody of the story who was only going to talk. */
    public void fromStory(
            CampaignId campaign, AccountId who, MapId map, List<Arrival<PageId>> arrivals, boolean hidden) {
        seats.asDm(campaign, who);
        battlefield.put(
                campaign,
                map,
                who,
                arrivals.stream()
                        .map(it -> {
                            var person = pages.person(campaign, it.who());
                            var monster = person.monster()
                                    .orElseThrow(() -> new RefusedException(EncounterProblem.WITHOUT_A_SHEET));
                            var fighter = catalogue.fighter(monster, who);
                            return newcomer(campaign, it, alone(fighter, Optional.of(person)), false);
                        })
                        .toList(),
                hidden);
    }

    private static PreparedEnemy alone(Fighter fighter, Optional<Encounters.Person> person) {
        var name = person.map(Encounters.Person::name).orElse(fighter.card().name());
        var enemy = Enemy.one(new EnemyId(UUID.randomUUID()), fighter.card().id(), Optional.empty(), name);
        return new PreparedEnemy(
                enemy,
                fighter,
                person.flatMap(Encounters.Person::face).or(() -> fighter.card().face()));
    }

    private Newcomer newcomer(CampaignId campaign, Arrival<?> arrival, PreparedEnemy it, boolean inLair) {
        var fighter = it.fighter();
        return new Newcomer(
                arrival.token(),
                it.enemy().name(),
                it.face().map(face -> imageFor(campaign, it, face)),
                fighter.card().emblem().orElseThrow(),
                fighter.size(),
                it.enemy().hitPoints().orElse(fighter.hitPoints()),
                it.enemy().armorClass().orElse(fighter.armorClass()),
                fighter.initiative(),
                fighter.speed(),
                fighter.card().id(),
                powers(fighter, inLair),
                arrival.at().x(),
                arrival.at().y());
    }

    private static List<Power> powers(Fighter fighter, boolean inLair) {
        return inLair ? fighter.powersInLair() : fighter.powers();
    }

    /** The one of a monster belongs to the DM, and the players could not see it. The one of a person is already here. */
    private ImageId imageFor(CampaignId campaign, PreparedEnemy it, ImageId face) {
        return it.fighter().card().face().filter(face::equals).isPresent() ? images.faceIn(campaign, face) : face;
    }
}
