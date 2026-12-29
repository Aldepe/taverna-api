package io.github.aldepe.taverna.story.application;

import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.story.domain.PageId;
import io.github.aldepe.taverna.story.domain.Stage;
import java.util.Set;

public interface StageRepositoryPort {

    Stage read(CampaignId campaign);

    /** Whoever comes next to change the same story waits until this use case ends. */
    Stage hold(CampaignId campaign);

    void save(Stage stage);

    /** The players who came to a session. */
    Set<AccountId> guestsOf(PageId session);

    void welcome(PageId session, AccountId guest);
}
