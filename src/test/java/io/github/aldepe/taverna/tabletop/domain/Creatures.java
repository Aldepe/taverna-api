package io.github.aldepe.taverna.tabletop.domain;

import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.shared.CreatureId;
import io.github.aldepe.taverna.shared.MapId;
import io.github.aldepe.taverna.shared.TokenId;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Somebody to play with in the tests. */
public final class Creatures {

    private Creatures() {}

    public static Creature monster(CampaignId campaign, String name, int points, int bonus) {
        return creature(campaign, name, Optional.empty(), points, bonus);
    }

    public static Creature character(CampaignId campaign, String name, AccountId owner, int points, int bonus) {
        return creature(campaign, name, Optional.of(owner), points, bonus);
    }

    private static Creature creature(
            CampaignId campaign, String name, Optional<AccountId> owner, int points, int bonus) {
        return new Creature(
                new CreatureId(UUID.randomUUID()),
                campaign,
                new Look(name, Optional.empty(), 1, owner),
                Optional.of(Health.full(points)),
                new Stats(Optional.of(12), bonus, "9 m"),
                List.of(),
                "",
                Optional.empty(),
                0);
    }

    public static Token on(MapId map, Creature creature, boolean hidden) {
        return new Token(new TokenId(UUID.randomUUID()), map, creature, new Point(50, 50), 0, hidden, 0);
    }
}
