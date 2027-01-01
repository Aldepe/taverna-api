package io.github.aldepe.taverna.tabletop.infrastructure.persistence;

import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.shared.ImageId;
import io.github.aldepe.taverna.tabletop.application.GameTableRepositoryPort;
import io.github.aldepe.taverna.tabletop.domain.GameTable;
import org.springframework.stereotype.Repository;

@Repository
class JpaGameTableRepository implements GameTableRepositoryPort {

    private final GameTableJpaRepository tables;

    JpaGameTableRepository(GameTableJpaRepository tables) {
        this.tables = tables;
    }

    @Override
    public GameTable read(CampaignId campaign) {
        return tables.findById(campaign.value())
                .map(GameTableEntity::toTable)
                .orElseGet(() -> GameTable.empty(campaign));
    }

    /** The row has to be there to be locked. It is only missing until the first change of a campaign. */
    @Override
    public GameTable hold(CampaignId campaign) {
        return tables.findAndLock(campaign.value())
                .orElseGet(() -> {
                    var empty = GameTable.empty(campaign);
                    tables.addIfMissing(campaign.value(), empty.playersDraw(), empty.stamp());
                    return tables.findAndLock(campaign.value()).orElseThrow();
                })
                .toTable();
    }

    @Override
    public void save(GameTable table) {
        tables.findById(table.campaign().value()).orElseThrow().edit(table);
    }

    @Override
    public boolean shows(ImageId image) {
        return tables.shows(image.value());
    }
}
