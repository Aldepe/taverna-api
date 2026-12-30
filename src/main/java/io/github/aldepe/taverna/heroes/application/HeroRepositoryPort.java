package io.github.aldepe.taverna.heroes.application;

import io.github.aldepe.taverna.heroes.domain.Companion;
import io.github.aldepe.taverna.heroes.domain.Hero;
import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.shared.CreatureId;
import io.github.aldepe.taverna.shared.EntryId;
import java.util.List;
import java.util.Optional;

/** The sheets go away with their creatures, and the companions with theirs. */
public interface HeroRepositoryPort {

    Optional<Hero> find(CampaignId campaign, CreatureId id);

    List<Hero> in(CampaignId campaign);

    /** Also the first time. */
    void save(Hero hero);

    /** The level of the group, which is where the new ones begin. */
    int partyLevel(CampaignId campaign);

    void savePartyLevel(CampaignId campaign, int level);

    /** Whether any character of any campaign points at it. */
    boolean areUsing(EntryId entry);

    List<Companion> companionsIn(CampaignId campaign);

    void add(Companion companion);
}
