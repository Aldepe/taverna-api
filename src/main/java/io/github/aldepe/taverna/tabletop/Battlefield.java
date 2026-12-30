package io.github.aldepe.taverna.tabletop;

import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.shared.Emblem;
import io.github.aldepe.taverna.shared.EntryId;
import io.github.aldepe.taverna.shared.ImageId;
import io.github.aldepe.taverna.shared.MapId;
import io.github.aldepe.taverna.shared.Power;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** For the modules that know who somebody has to fight against. */
public interface Battlefield {

    /**
     * Somebody who arrives at a map with all their numbers. The name is the one of their kind: if there are several, each
     * one gets a number. The place is the one of its centre, in pixels of the image of the map.
     */
    record Newcomer(
            UUID token,
            String name,
            Optional<ImageId> image,
            Emblem emblem,
            double size,
            int hitPoints,
            int armorClass,
            int initiative,
            String speed,
            EntryId monster,
            List<Power> powers,
            double x,
            double y) {

        public Newcomer {
            powers = List.copyOf(powers);
        }
    }

    /**
     * Puts all of them on the map, or none. The ones that were already there, because the answer got lost and this is the
     * second time, stay as they are.
     */
    void put(CampaignId campaign, MapId map, AccountId dm, List<Newcomer> newcomers, boolean hidden);
}
