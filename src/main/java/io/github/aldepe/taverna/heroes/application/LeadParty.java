package io.github.aldepe.taverna.heroes.application;

import io.github.aldepe.taverna.heroes.domain.Belonging;
import io.github.aldepe.taverna.heroes.domain.HeroEvent.GiftGiven;
import io.github.aldepe.taverna.heroes.domain.HeroEvent.PartyLevelChanged;
import io.github.aldepe.taverna.heroes.domain.HeroProblem;
import io.github.aldepe.taverna.heroes.domain.Purse;
import io.github.aldepe.taverna.rulebook.HeroClass;
import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.shared.CreatureId;
import io.github.aldepe.taverna.shared.RefusedException;
import io.github.aldepe.taverna.shared.UseCase;
import java.util.ArrayList;
import java.util.List;

/** What the DM does with the group: say when they go up a level, and share out what they have found. */
@UseCase
public class LeadParty {

    private final HeroDesk desk;
    private final HeroRepositoryPort heroes;
    private final HeroEventsPort events;

    LeadParty(HeroDesk desk, HeroRepositoryPort heroes, HeroEventsPort events) {
        this.desk = desk;
        this.heroes = heroes;
        this.events = events;
    }

    /** The ones who were with the group stay with it, and nobody is left behind. Whoever is ahead stays there. */
    public void grant(CampaignId campaign, AccountId who, int level) {
        mustExist(level);
        var turn = desk.turnOfDm(campaign, who);
        var before = heroes.partyLevel(campaign);
        heroes.savePartyLevel(campaign, level);
        events.publish(new PartyLevelChanged(campaign, level));
        turn.all().stream()
                .filter(it -> it.hero().granted() < level || it.hero().granted() == before)
                .filter(it -> it.hero().granted() != level)
                .forEach(it -> turn.save(it, it.hero().upTo(level)));
    }

    public void grant(CampaignId campaign, AccountId who, CreatureId id, int level) {
        mustExist(level);
        var turn = desk.turnOfDm(campaign, who);
        var before = turn.open(id);
        if (before.hero().granted() != level) {
            turn.save(before, before.hero().upTo(level));
        }
    }

    private static void mustExist(int level) {
        if (level < 1 || level > HeroClass.LEVELS) {
            throw new RefusedException(HeroProblem.HERO_NOT_VALID);
        }
    }

    /** It goes to their things and to their purse, and whoever plays with them is told what it is. */
    public void give(CampaignId campaign, AccountId who, CreatureId id, List<Belonging> gifts, Purse coins) {
        var turn = desk.turnOfDm(campaign, who);
        var before = turn.open(id);
        var hero = before.hero();
        var things = new ArrayList<>(hero.build().things());
        gifts.forEach(gift -> addTo(things, gift));
        turn.save(before, hero.carrying(things, hero.build().purse().with(coins)));
        events.publish(new GiftGiven(campaign, id, before.figure().owner(), gifts, coins));
    }

    /** If they already had some of the same, now they have more of them. */
    private static void addTo(List<Belonging> things, Belonging gift) {
        for (var i = 0; i < things.size(); i++) {
            var thing = things.get(i);
            if (thing.isLike(gift)) {
                things.set(i, thing.withMore(gift.count()));
                return;
            }
        }
        things.add(gift);
    }
}
