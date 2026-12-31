package io.github.aldepe.taverna.atlas.application;

import io.github.aldepe.taverna.atlas.domain.Banner;
import io.github.aldepe.taverna.atlas.domain.Pin;
import io.github.aldepe.taverna.atlas.domain.Route;
import io.github.aldepe.taverna.atlas.domain.RouteId;
import io.github.aldepe.taverna.atlas.domain.WorldMap;
import io.github.aldepe.taverna.atlas.domain.WorldMapId;
import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.shared.ImageId;
import io.github.aldepe.taverna.shared.PageId;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public interface AtlasRepositoryPort {

    /** Whatever else changes in the atlas of this campaign waits until this is over. */
    void hold(CampaignId campaign);

    Optional<Banner> banner(CampaignId campaign);

    /** Only when it is held. */
    void carry(CampaignId campaign, Optional<Banner> banner);

    /** In the order in which they arrived. */
    List<WorldMap> in(CampaignId campaign);

    Optional<WorldMap> find(CampaignId campaign, WorldMapId id);

    void add(WorldMap map);

    void save(WorldMap map);

    /** With everything on it. */
    void delete(WorldMapId id);

    /** All the ones of the campaign at once. The maps with nothing on them are not there. */
    Map<WorldMapId, List<Pin>> pinsIn(CampaignId campaign);

    List<Pin> pinsOn(WorldMapId map);

    /** If the place was already on this map, it changes. */
    void put(WorldMapId map, Pin pin);

    /** The routes that begin or end there go with it. */
    void takeOut(WorldMapId map, PageId place);

    Map<WorldMapId, List<Route>> routesIn(CampaignId campaign);

    List<Route> routesOn(WorldMapId map);

    void put(WorldMapId map, Route route);

    void delete(WorldMapId map, RouteId route);

    /** Whether it is the image of a map that the players can see whole. */
    boolean shows(ImageId image);
}
