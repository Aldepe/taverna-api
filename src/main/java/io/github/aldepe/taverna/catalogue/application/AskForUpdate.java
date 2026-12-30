package io.github.aldepe.taverna.catalogue.application;

import io.github.aldepe.taverna.campaigns.CampaignSeats;
import io.github.aldepe.taverna.catalogue.domain.EntrySource;
import io.github.aldepe.taverna.catalogue.domain.SourceId;
import io.github.aldepe.taverna.catalogue.domain.SourceState;
import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.shared.UseCase;
import java.util.List;

/** For the DM: when each source was asked for the last time, and to ask now. */
@UseCase
public class AskForUpdate {

    private final CampaignSeats seats;
    private final SourceRepositoryPort sources;
    private final UpdatesPort updates;

    AskForUpdate(CampaignSeats seats, SourceRepositoryPort sources, UpdatesPort updates) {
        this.seats = seats;
        this.sources = sources;
        this.updates = updates;
    }

    /** The books are apart, because each DM chooses theirs. */
    public List<SourceState> read(CampaignId campaign, AccountId who) {
        seats.asDm(campaign, who);
        return sources.all().stream()
                .filter(state -> state.source().book().isEmpty())
                .toList();
    }

    /** It goes on by itself after this. */
    public void execute(CampaignId campaign, AccountId who) {
        seats.asDm(campaign, who);
        updates.ask(SourceId.of(EntrySource.PUBLIC_API));
    }
}
