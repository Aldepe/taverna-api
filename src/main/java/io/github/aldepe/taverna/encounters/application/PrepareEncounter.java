package io.github.aldepe.taverna.encounters.application;

import io.github.aldepe.taverna.catalogue.Catalogue;
import io.github.aldepe.taverna.encounters.domain.EncounterProblem;
import io.github.aldepe.taverna.encounters.domain.Enemy;
import io.github.aldepe.taverna.encounters.domain.EnemyId;
import io.github.aldepe.taverna.encounters.domain.Party;
import io.github.aldepe.taverna.encounters.domain.Spot;
import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.shared.EntryId;
import io.github.aldepe.taverna.shared.PageId;
import io.github.aldepe.taverna.shared.RefusedException;
import io.github.aldepe.taverna.shared.UseCase;
import io.github.aldepe.taverna.story.Encounters;
import java.util.List;
import java.util.Optional;

/** What the DM does at home: who is in an encounter, how many, with which numbers and where they wait. */
@UseCase
public class PrepareEncounter {

    private final Preparations preparations;
    private final Catalogue catalogue;
    private final Encounters pages;

    PrepareEncounter(Preparations preparations, Catalogue catalogue, Encounters pages) {
        this.preparations = preparations;
        this.catalogue = catalogue;
        this.pages = pages;
    }

    public Prepared read(CampaignId campaign, AccountId who, PageId encounter) {
        return preparations.read(campaign, who, encounter);
    }

    public void forParty(CampaignId campaign, AccountId who, PageId encounter, Party party) {
        preparations.change(campaign, who, encounter, it -> it.forParty(party));
    }

    public void inLair(CampaignId campaign, AccountId who, PageId encounter, boolean inLair) {
        preparations.change(campaign, who, encounter, it -> it.inLair(inLair));
    }

    /** The web chooses the identifiers, so sending it twice, because the first answer got lost, adds only one. */
    public void addMonster(CampaignId campaign, AccountId who, PageId encounter, EnemyId id, EntryId monster) {
        preparations.change(
                campaign,
                who,
                encounter,
                it -> it.with(Enemy.one(
                        id,
                        monster,
                        Optional.empty(),
                        catalogue.fighter(monster, who).card().name())));
    }

    /** Somebody of the story, who has to have the numbers of a monster already. */
    public void addPerson(CampaignId campaign, AccountId who, PageId encounter, EnemyId id, PageId whom) {
        preparations.change(campaign, who, encounter, it -> {
            var person = pages.person(campaign, whom);
            var monster = person.monster().orElseThrow(() -> new RefusedException(EncounterProblem.WITHOUT_A_SHEET));
            return it.with(Enemy.one(id, monster, Optional.of(whom), person.name()));
        });
    }

    /** Without points or without an armour class, it has the ones of its monster. */
    public void change(
            CampaignId campaign,
            AccountId who,
            PageId encounter,
            EnemyId id,
            String name,
            int count,
            Optional<Integer> hitPoints,
            Optional<Integer> armorClass) {
        preparations.change(
                campaign,
                who,
                encounter,
                it -> it.changing(id, enemy -> enemy.changed(name, count, hitPoints, armorClass)));
    }

    /** All the spots of these enemies, and not one more. */
    public void place(CampaignId campaign, AccountId who, PageId encounter, EnemyId id, List<Spot> spots) {
        preparations.change(campaign, who, encounter, it -> it.changing(id, enemy -> enemy.waitingAt(spots)));
    }

    public void remove(CampaignId campaign, AccountId who, PageId encounter, EnemyId id) {
        preparations.change(campaign, who, encounter, it -> it.without(id));
    }
}
