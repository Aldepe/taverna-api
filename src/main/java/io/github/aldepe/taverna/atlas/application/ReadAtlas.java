package io.github.aldepe.taverna.atlas.application;

import io.github.aldepe.taverna.atlas.domain.SeenWorldMap;
import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.shared.UseCase;
import java.util.List;
import java.util.Optional;

/** All the maps of the world of a campaign, as whoever is looking knows them. */
@UseCase
public class ReadAtlas {

    private final Cartographer cartographer;

    ReadAtlas(Cartographer cartographer) {
        this.cartographer = cartographer;
    }

    public List<SeenWorldMap> execute(CampaignId campaign, AccountId who) {
        var viewer = cartographer.member(campaign, who);
        return cartographer.openAll(campaign).stream()
                .map(map -> map.seenBy(viewer))
                .flatMap(Optional::stream)
                .toList();
    }
}
