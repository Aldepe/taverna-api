package io.github.aldepe.taverna.heroes.domain;

import java.util.UUID;

/** What somebody gets to know about a change. It has already lost whatever is not for them, so all of it can travel. */
public sealed interface HeroNews
        permits HeroNews.HeroSeen,
                HeroNews.RequestSeen,
                HeroNews.RequestOver,
                HeroEvent.HeroGone,
                HeroEvent.CompanionGone,
                HeroEvent.PartyLevelChanged,
                HeroEvent.GiftGiven {

    record HeroSeen(SeenHero hero) implements HeroNews {}

    record RequestSeen(SeenRequest request) implements HeroNews {}

    record RequestOver(UUID request) implements HeroNews {}
}
