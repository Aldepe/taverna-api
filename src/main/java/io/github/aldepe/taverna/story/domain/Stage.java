package io.github.aldepe.taverna.story.domain;

import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.shared.PageId;
import io.github.aldepe.taverna.shared.Viewer;
import java.util.Objects;
import java.util.Optional;

/** What is going on now: the scene on the screen of everybody, if there is one, and the session that is being played. */
public record Stage(CampaignId campaign, Optional<PageId> scene, Optional<PageId> session) {

    public Stage {
        Objects.requireNonNull(campaign, "campaign");
        Objects.requireNonNull(scene, "scene");
        Objects.requireNonNull(session, "session");
    }

    public static Stage empty(CampaignId campaign) {
        return new Stage(campaign, Optional.empty(), Optional.empty());
    }

    public Stage showing(Optional<PageId> newScene) {
        return new Stage(campaign, newScene, session);
    }

    public Stage playing(Optional<PageId> newSession) {
        return new Stage(campaign, scene, newSession);
    }

    public SeenStage seenBy(Viewer viewer, Shown shown) {
        return new SeenStage(scene.filter(id -> shown.to(viewer, id)), session.filter(id -> shown.to(viewer, id)));
    }
}
