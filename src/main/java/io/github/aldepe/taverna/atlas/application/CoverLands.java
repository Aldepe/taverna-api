package io.github.aldepe.taverna.atlas.application;

import io.github.aldepe.taverna.atlas.domain.AtlasProblem;
import io.github.aldepe.taverna.atlas.domain.Banner;
import io.github.aldepe.taverna.atlas.domain.Explored;
import io.github.aldepe.taverna.atlas.domain.WorldMap;
import io.github.aldepe.taverna.atlas.domain.WorldMapId;
import io.github.aldepe.taverna.images.ImagePieces;
import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.Area;
import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.shared.RefusedException;
import io.github.aldepe.taverna.shared.UseCase;
import java.util.List;
import java.util.Optional;

/**
 * Covers the lands that nobody knows. From then on, the players only get the parts of the image where they have been, so
 * it has to be in pieces before.
 */
@UseCase
public class CoverLands {

    private final Cartographer cartographer;
    private final AtlasRepositoryPort atlas;
    private final ImagePieces pieces;

    CoverLands(Cartographer cartographer, AtlasRepositoryPort atlas, ImagePieces pieces) {
        this.cartographer = cartographer;
        this.atlas = atlas;
        this.pieces = pieces;
    }

    /** The DM's browser cuts the image. Once for each map is enough. */
    public void cut(CampaignId campaign, WorldMapId id, AccountId who, List<byte[]> cut) {
        cartographer.asDm(campaign, who);
        pieces.keep(cartographer.map(campaign, id).image(), cut);
    }

    /** If it was covered already, only how far the group sees changes. What is around them is never covered. */
    public void cover(CampaignId campaign, WorldMapId id, AccountId who, double reach) {
        cartographer.turnOfDm(campaign, who);
        var map = cartographer.map(campaign, id);
        if (!pieces.areThere(map.image())) {
            throw new RefusedException(AtlasProblem.WORLD_MAP_NOT_IN_PIECES);
        }
        var explored =
                map.explored().map(it -> it.reaching(reach)).orElseGet(() -> Explored.nothing(map.mesh(), reach));
        var here = atlas.banner(campaign).filter(banner -> banner.isOn(id)).map(Banner::at);
        save(map, Optional.of(here.map(at -> explored.along(List.of(at))).orElse(explored)));
    }

    public void takeAway(CampaignId campaign, WorldMapId id, AccountId who) {
        cartographer.turnOfDm(campaign, who);
        save(cartographer.map(campaign, id), Optional.empty());
    }

    /** By hand: these lands are known from now on, or nobody has ever been there. */
    public void explore(CampaignId campaign, WorldMapId id, AccountId who, String area, boolean known) {
        cartographer.turnOfDm(campaign, who);
        var map = cartographer.map(campaign, id);
        var explored = map.explored().orElseThrow(() -> new RefusedException(AtlasProblem.NOTHING_COVERS_IT));
        var lands = Area.read(map.mesh(), area, AtlasProblem.LANDS_NOT_VALID);
        save(map, Optional.of(known ? explored.with(lands) : explored.without(lands)));
    }

    private void save(WorldMap map, Optional<Explored> explored) {
        cartographer.change(map, () -> atlas.save(map.exploring(explored)));
    }
}
