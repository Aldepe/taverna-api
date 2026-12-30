package io.github.aldepe.taverna.dice.application;

import io.github.aldepe.taverna.dice.domain.Roll;
import io.github.aldepe.taverna.dice.domain.Tally;
import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.shared.PageId;
import io.github.aldepe.taverna.shared.RollId;
import io.github.aldepe.taverna.shared.Viewer;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface RollRepositoryPort {

    Optional<Roll> find(RollId id);

    /** The last ones that this person can know something about, the newest first. */
    List<Roll> last(CampaignId campaign, Viewer viewer, Instant before, int most);

    void add(Roll roll);

    /** Only what can change about it, which is the portion. */
    void settle(Roll roll);

    /** Only of the ones that everybody has seen. */
    List<Tally> talliesOf(CampaignId campaign, PageId evening);
}
