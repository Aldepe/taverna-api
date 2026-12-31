package io.github.aldepe.taverna.atlas.application;

import io.github.aldepe.taverna.archive.CampaignReader;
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
        readAtlas.execute(campaign, dm);
        atlas.banner(campaign);
    }
}
