package io.github.aldepe.taverna.heroes.application;

import io.github.aldepe.taverna.heroes.domain.Request;
import io.github.aldepe.taverna.shared.CampaignId;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** What the DM has asked for and is still in front of them. */
public interface RequestRepositoryPort {

    Optional<Request> find(CampaignId campaign, UUID id);

    /** The newest first. */
    List<Request> in(CampaignId campaign);

    /** Also the first time. */
    void save(Request request);

    void delete(UUID id);
}
