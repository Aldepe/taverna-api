package io.github.aldepe.taverna.story.infrastructure.persistence;

import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.story.domain.PageId;
import io.github.aldepe.taverna.story.domain.Stage;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.util.Optional;
import java.util.UUID;

@Entity
@Table(name = "stage")
class StageEntity {

    @Id
    @Column(name = "campaign_id")
    private UUID campaignId;

    @Column(name = "scene_id")
    private UUID sceneId;

    @Column(name = "session_id")
    private UUID sessionId;

    /** For Hibernate. */
    protected StageEntity() {}

    void edit(Stage stage) {
        this.sceneId = stage.scene().map(PageId::value).orElse(null);
        this.sessionId = stage.session().map(PageId::value).orElse(null);
    }

    Stage toStage() {
        return new Stage(
                new CampaignId(campaignId),
                Optional.ofNullable(sceneId).map(PageId::new),
                Optional.ofNullable(sessionId).map(PageId::new));
    }
}
