package io.github.aldepe.taverna.tabletop.application;

import io.github.aldepe.taverna.campaigns.CampaignSeats;
import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.Area;
import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.shared.MapId;
import io.github.aldepe.taverna.shared.RefusedException;
import io.github.aldepe.taverna.shared.UseCase;
import io.github.aldepe.taverna.tabletop.domain.Fog;
import io.github.aldepe.taverna.tabletop.domain.TabletopProblem;
import java.util.Optional;
import java.util.function.BiFunction;

/** The DM uncovers a part of a map by hand, or covers it again, for everybody or only for one of the players. */
@UseCase
public class OpenPlaces {

    private final Desk desk;
    private final CampaignSeats seats;
    private final FogRepositoryPort fogs;
    private final Lookout lookout;

    OpenPlaces(Desk desk, CampaignSeats seats, FogRepositoryPort fogs, Lookout lookout) {
        this.desk = desk;
        this.seats = seats;
        this.fogs = fogs;
        this.lookout = lookout;
    }

    public void open(CampaignId campaign, MapId map, AccountId who, String area, Optional<AccountId> only) {
        change(campaign, map, who, area, only, (fog, part) -> fog.opened(part, only));
    }

    public void close(CampaignId campaign, MapId map, AccountId who, String area, Optional<AccountId> only) {
        change(campaign, map, who, area, only, (fog, part) -> fog.closed(part, only));
    }

    private void change(
            CampaignId campaign,
            MapId id,
            AccountId who,
            String area,
            Optional<AccountId> only,
            BiFunction<Fog, Area, Fog> how) {
        var turn = desk.turnOfDm(campaign, who);
        var map = turn.open(id);
        only.ifPresent(player -> mustPlay(campaign, player));
        var fog = fogs.on(id).orElseThrow(() -> new RefusedException(TabletopProblem.NO_FOG));
        var part = Area.read(fog.mesh(), area, TabletopProblem.AREA_NOT_VALID);
        lookout.change(turn, map, before -> how.apply(before, part));
    }

    private void mustPlay(CampaignId campaign, AccountId player) {
        if (seats.in(campaign).stream().noneMatch(seat -> seat.account().equals(player) && !seat.dm())) {
            throw new RefusedException(TabletopProblem.READER_NOT_FOUND);
        }
    }
}
