package io.github.aldepe.taverna.story.infrastructure.persistence;

import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.story.application.StageRepositoryPort;
import io.github.aldepe.taverna.story.domain.PageId;
import io.github.aldepe.taverna.story.domain.Stage;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.stereotype.Repository;

@Repository
class JpaStageRepository implements StageRepositoryPort {

    private final StageJpaRepository stages;

    JpaStageRepository(StageJpaRepository stages) {
        this.stages = stages;
    }

    @Override
    public Stage read(CampaignId campaign) {
        return stages.findById(campaign.value()).map(StageEntity::toStage).orElseGet(() -> Stage.empty(campaign));
    }

    /** The row has to be there to be locked, also the first time. */
    @Override
    public Stage hold(CampaignId campaign) {
        stages.addIfMissing(campaign.value());
        return stages.findAndLock(campaign.value()).orElseThrow().toStage();
    }

    @Override
    public void save(Stage stage) {
        stages.findById(stage.campaign().value()).orElseThrow().edit(stage);
    }

    @Override
    public Set<AccountId> guestsOf(PageId session) {
        return stages.findGuests(session.value()).stream().map(AccountId::new).collect(Collectors.toSet());
    }

    @Override
    public void welcome(PageId session, AccountId guest) {
        stages.addGuest(session.value(), guest.value());
    }
}
