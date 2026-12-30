package io.github.aldepe.taverna.heroes.domain;

import io.github.aldepe.taverna.heroes.domain.HeroNews.HeroSeen;
import io.github.aldepe.taverna.heroes.domain.HeroNews.RequestOver;
import io.github.aldepe.taverna.heroes.domain.HeroNews.RequestSeen;
import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.shared.CreatureId;
import io.github.aldepe.taverna.shared.Viewer;
import java.util.List;
import java.util.Optional;

/** Something that has happened to a character, besides what the table already tells. */
public sealed interface HeroEvent {

    CampaignId campaign();

    /** What this person gets to know about it: all of it, a part or nothing. */
    Optional<? extends HeroNews> seenBy(Viewer viewer);

    /** Whoever would see the same as before does not even find out that something has changed. */
    record HeroChanged(Optional<OpenHero> before, OpenHero hero) implements HeroEvent {

        @Override
        public CampaignId campaign() {
            return hero.hero().campaign();
        }

        @Override
        public Optional<HeroSeen> seenBy(Viewer viewer) {
            return Optional.of(hero.seenBy(viewer))
                    .filter(now ->
                            before.filter(old -> old.seenBy(viewer).equals(now)).isEmpty())
                    .map(HeroSeen::new);
        }
    }

    /** Everybody already knew that they were there. */
    record HeroGone(CampaignId campaign, CreatureId hero) implements HeroEvent, HeroNews {

        @Override
        public Optional<HeroGone> seenBy(Viewer viewer) {
            return Optional.of(this);
        }
    }

    /** Nobody else knew whether that animal was with somebody. */
    record CompanionGone(CampaignId campaign, Optional<AccountId> owner, Companion companion)
            implements HeroEvent, HeroNews {

        @Override
        public Optional<CompanionGone> seenBy(Viewer viewer) {
            return Optional.of(this)
                    .filter(it -> viewer.dm()
                            || owner.filter(viewer.account()::equals).isPresent());
        }
    }

    /** The DM has said which level the group goes up to. */
    record PartyLevelChanged(CampaignId campaign, int level) implements HeroEvent, HeroNews {

        @Override
        public Optional<PartyLevelChanged> seenBy(Viewer viewer) {
            return Optional.of(this);
        }
    }

    /** Only whoever gets it finds out, and the DM, who has given it. */
    record GiftGiven(CampaignId campaign, CreatureId hero, Optional<AccountId> to, List<Belonging> things, Purse purse)
            implements HeroEvent, HeroNews {

        public GiftGiven {
            things = List.copyOf(things);
        }

        @Override
        public Optional<GiftGiven> seenBy(Viewer viewer) {
            return Optional.of(this)
                    .filter(it ->
                            viewer.dm() || to.filter(viewer.account()::equals).isPresent());
        }
    }

    /** The DM wants somebody to roll for something, or somebody has already done it. */
    record RequestChanged(Optional<Request> before, Request request) implements HeroEvent {

        @Override
        public CampaignId campaign() {
            return request.campaign();
        }

        /** That somebody else has already rolled is not for the others. */
        @Override
        public Optional<RequestSeen> seenBy(Viewer viewer) {
            var now = request.seenBy(viewer);
            return now.filter(it -> !now.equals(before.flatMap(old -> old.seenBy(viewer))))
                    .map(RequestSeen::new);
        }
    }

    record RequestGone(Request request) implements HeroEvent {

        @Override
        public CampaignId campaign() {
            return request.campaign();
        }

        @Override
        public Optional<RequestOver> seenBy(Viewer viewer) {
            return request.seenBy(viewer).map(it -> new RequestOver(request.id()));
        }
    }
}
