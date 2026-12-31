package io.github.aldepe.taverna.tabletop.application;

import io.github.aldepe.taverna.archive.CampaignReader;
import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.shared.UseCase;

/** The maps of a campaign that has come in a file, with everything that is on them. */
@UseCase
public class CheckTabletop implements CampaignReader {

    private final ListMaps listMaps;
    private final ReadMap readMap;
    private final ListCharacters listCharacters;
    private final FogRepositoryPort fogs;

    CheckTabletop(ListMaps listMaps, ReadMap readMap, ListCharacters listCharacters, FogRepositoryPort fogs) {
        this.listMaps = listMaps;
        this.readMap = readMap;
        this.listCharacters = listCharacters;
        this.fogs = fogs;
    }

    @Override
    public void readAll(CampaignId campaign, AccountId dm) {
        listCharacters.execute(campaign, dm);
        for (var map : listMaps.execute(campaign, dm)) {
            readMap.execute(campaign, map.id(), dm);
            fogs.on(map.id());
        }
    }
}
