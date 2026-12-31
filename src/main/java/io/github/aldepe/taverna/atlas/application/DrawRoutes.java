package io.github.aldepe.taverna.atlas.application;

import io.github.aldepe.taverna.atlas.domain.AtlasProblem;
import io.github.aldepe.taverna.atlas.domain.Route;
import io.github.aldepe.taverna.atlas.domain.RouteId;
import io.github.aldepe.taverna.atlas.domain.WorldMapId;
import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.shared.RefusedException;
import io.github.aldepe.taverna.shared.UseCase;

/** The roads and the ways by sea between the places of a map. */
@UseCase
public class DrawRoutes {

    static final int MAX_ROUTES = 300;

    private final Cartographer cartographer;
    private final AtlasRepositoryPort atlas;

    DrawRoutes(Cartographer cartographer, AtlasRepositoryPort atlas) {
        this.cartographer = cartographer;
        this.atlas = atlas;
    }

    /** The web chooses the identifiers, so sending it twice draws only one. If it was already there, it changes. */
    public void put(CampaignId campaign, WorldMapId id, AccountId who, Route wanted) {
        cartographer.turnOfDm(campaign, who);
        var map = cartographer.map(campaign, id);
        var open = cartographer.open(map);
        if (open.pin(wanted.from()).isEmpty() || open.pin(wanted.to()).isEmpty()) {
            throw new RefusedException(AtlasProblem.PIN_NOT_FOUND);
        }
        if (open.route(wanted.id()).isEmpty() && open.routes().size() >= MAX_ROUTES) {
            throw new RefusedException(AtlasProblem.TOO_MANY_ROUTES);
        }
        var bends = wanted.bends().stream().map(map::inside).toList();
        var route = new Route(wanted.id(), wanted.from(), wanted.to(), bends, wanted.surface());
        cartographer.change(map, () -> atlas.put(id, route));
    }

    public void delete(CampaignId campaign, WorldMapId id, AccountId who, RouteId route) {
        cartographer.turnOfDm(campaign, who);
        var map = cartographer.map(campaign, id);
        cartographer.change(map, () -> atlas.delete(id, route));
    }
}
