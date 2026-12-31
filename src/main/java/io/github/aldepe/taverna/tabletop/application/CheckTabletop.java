package io.github.aldepe.taverna.tabletop.application;

import static io.github.aldepe.taverna.archive.CampaignReader.mustFit;

import io.github.aldepe.taverna.archive.CampaignReader;
import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.shared.UseCase;
import io.github.aldepe.taverna.tabletop.domain.TabletopProblem;

/** The maps of a campaign that has come in a file, with everything that is on them. */
@UseCase
public class CheckTabletop implements CampaignReader {

    private final ListMaps listMaps;
    private final ReadMap readMap;
    private final ListCharacters listCharacters;
    private final CreatureRepositoryPort creatures;
    private final FogRepositoryPort fogs;

    CheckTabletop(
            ListMaps listMaps,
            ReadMap readMap,
            ListCharacters listCharacters,
            CreatureRepositoryPort creatures,
            FogRepositoryPort fogs) {
        this.listMaps = listMaps;
        this.readMap = readMap;
        this.listCharacters = listCharacters;
        this.creatures = creatures;
        this.fogs = fogs;
    }

    @Override
    public void readAll(CampaignId campaign, AccountId dm) {
        mustFit(creatures.count(campaign), PutToken.MAX_CREATURES, TabletopProblem.TOO_MANY_THINGS);
        listCharacters.execute(campaign, dm);
        for (var map : listMaps.execute(campaign, dm)) {
            var open = readMap.execute(campaign, map.id(), dm);
            mustFit(open.tokens().size(), PutToken.MAX_TOKENS, TabletopProblem.TOO_MANY_THINGS);
            mustFit(open.drawings().size(), Draw.MAX_DRAWINGS, TabletopProblem.TOO_MANY_THINGS);
            mustFit(open.walls().size(), BuildWalls.MAX_WALLS, TabletopProblem.TOO_MANY_THINGS);
            fogs.on(map.id());
        }
    }
}
