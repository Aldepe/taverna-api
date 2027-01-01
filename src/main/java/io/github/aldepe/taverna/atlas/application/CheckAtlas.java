package io.github.aldepe.taverna.atlas.application;

import static io.github.aldepe.taverna.archive.CampaignReader.mustFit;

import io.github.aldepe.taverna.archive.CampaignReader;
import io.github.aldepe.taverna.atlas.domain.AtlasProblem;
import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.shared.UseCase;

/** The maps of the world of a campaign that has come in a file, with their pins and their routes. */
@UseCase
public class CheckAtlas implements CampaignReader {

    private final ReadAtlas readAtlas;
    private final AtlasRepositoryPort atlas;

    CheckAtlas(ReadAtlas readAtlas, AtlasRepositoryPort atlas) {
        this.readAtlas = readAtlas;
        this.atlas = atlas;
    }

    @Override
    public void readAll(CampaignId campaign, AccountId dm) {
        var maps = readAtlas.execute(campaign, dm);
        mustFit(maps.size(), AddWorldMap.MAX_MAPS, AtlasProblem.TOO_MANY_WORLD_MAPS);
        maps.forEach(map -> {
            mustFit(map.pins().size(), PlacePins.MAX_PINS, AtlasProblem.TOO_MANY_PINS);
            mustFit(map.routes().size(), DrawRoutes.MAX_ROUTES, AtlasProblem.TOO_MANY_ROUTES);
        });
        atlas.banner(campaign);
    }
}
