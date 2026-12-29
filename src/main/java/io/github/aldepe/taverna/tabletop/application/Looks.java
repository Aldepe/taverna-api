package io.github.aldepe.taverna.tabletop.application;

import io.github.aldepe.taverna.campaigns.CampaignSeats;
import io.github.aldepe.taverna.images.ImageLibrary;
import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.shared.Helper;
import io.github.aldepe.taverna.shared.RefusedException;
import io.github.aldepe.taverna.tabletop.domain.Look;
import io.github.aldepe.taverna.tabletop.domain.TabletopProblem;

/** The image and the owner of a creature have to be of the same campaign. */
@Helper
final class Looks {

    private final CampaignSeats seats;
    private final ImageLibrary images;

    Looks(CampaignSeats seats, ImageLibrary images) {
        this.seats = seats;
        this.images = images;
    }

    void check(CampaignId campaign, Look look) {
        look.image().ifPresent(id -> images.checkToken(campaign, id));
        look.owner().ifPresent(id -> {
            if (seats.in(campaign).stream().noneMatch(seat -> seat.account().equals(id))) {
                throw new RefusedException(TabletopProblem.TOKEN_OWNER_NOT_FOUND);
            }
        });
    }
}
