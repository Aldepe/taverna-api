package io.github.aldepe.taverna.tabletop.application;

import io.github.aldepe.taverna.images.ImagePieces;
import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.shared.MapId;
import io.github.aldepe.taverna.shared.Mesh;
import io.github.aldepe.taverna.shared.RefusedException;
import io.github.aldepe.taverna.shared.UseCase;
import io.github.aldepe.taverna.tabletop.domain.Fog;
import io.github.aldepe.taverna.tabletop.domain.TabletopProblem;
import java.util.List;

/**
 * Puts fog on a map, and takes it away. From then on, the players only get the parts of the image that they have seen, so
 * it has to be in pieces before.
 */
@UseCase
public class CoverMap {

    private final Desk desk;
    private final FogRepositoryPort fogs;
    private final Lookout lookout;
    private final Pieces pieces;
    private final TokenRepositoryPort tokens;
    private final ImagePieces parts;

    CoverMap(
            Desk desk,
            FogRepositoryPort fogs,
            Lookout lookout,
            Pieces pieces,
            TokenRepositoryPort tokens,
            ImagePieces parts) {
        this.desk = desk;
        this.fogs = fogs;
        this.lookout = lookout;
        this.pieces = pieces;
        this.tokens = tokens;
        this.parts = parts;
    }

    /** The DM's browser cuts the image, because it is the one that has it open. Once for each map is enough. */
    public void cut(CampaignId campaign, MapId id, AccountId who, List<byte[]> cut) {
        var map = desk.open(campaign, id, desk.dm(campaign, who));
        parts.keep(map.map().image(), cut);
    }

    /** With eyes, the characters open it as they go. If there was fog already, only how it is opened changes. */
    public void cover(CampaignId campaign, MapId id, AccountId who, boolean eyes, boolean dark) {
        var turn = desk.turnOfDm(campaign, who);
        var map = turn.open(id);
        if (!parts.areThere(map.map().image())) {
            throw new RefusedException(TabletopProblem.NOT_IN_PIECES);
        }
        if (dark) {
            tokens.on(id).forEach(token -> pieces.readTheSheetOf(turn, token.creature()));
        }
        var fog = fogs.on(id)
                .orElseGet(() -> Fog.over(Mesh.over(map.map().width(), map.map().height())));
        lookout.cover(turn, map, fog.withEyes(eyes, dark));
    }

    public void takeAway(CampaignId campaign, MapId id, AccountId who) {
        var turn = desk.turnOfDm(campaign, who);
        lookout.takeAway(turn, turn.open(id));
    }
}
