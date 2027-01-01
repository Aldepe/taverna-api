package io.github.aldepe.taverna.archive.application;

import io.github.aldepe.taverna.archive.domain.Discarded;
import io.github.aldepe.taverna.archive.domain.Parcel;
import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.CampaignId;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface TrashRepositoryPort {

    void add(Discarded what, Parcel parcel);

    /** Nobody else can bring it back or empty it until this transaction ends. */
    Optional<Discarded> hold(UUID id);

    Parcel parcelOf(UUID id);

    /** The last one that was deleted goes first. */
    List<Discarded> in(CampaignId campaign);

    /** What was in no campaign. */
    List<Discarded> of(AccountId owner);

    List<Discarded> before(Instant when);

    void delete(UUID id);
}
