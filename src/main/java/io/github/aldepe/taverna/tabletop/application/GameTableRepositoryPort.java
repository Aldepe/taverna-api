package io.github.aldepe.taverna.tabletop.application;

import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.shared.ImageId;
import io.github.aldepe.taverna.tabletop.domain.GameTable;

public interface GameTableRepositoryPort {

    GameTable read(CampaignId campaign);

    /** Whoever comes next to change the same table waits until this use case ends. */
    GameTable hold(CampaignId campaign);

    void save(GameTable table);

    /**
     * Whether this player can see the image now: on the map that is on the table, on one of its tokens or on the medal of
     * one of their companions.
     */
    boolean shows(ImageId image, AccountId player);
}
