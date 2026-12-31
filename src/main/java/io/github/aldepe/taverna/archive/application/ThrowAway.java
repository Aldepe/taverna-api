package io.github.aldepe.taverna.archive.application;

import io.github.aldepe.taverna.archive.Trash;
import io.github.aldepe.taverna.archive.domain.Discarded;
import io.github.aldepe.taverna.archive.domain.Parcel;
import io.github.aldepe.taverna.campaigns.CampaignTrash;
import io.github.aldepe.taverna.images.ImageFiles;
import io.github.aldepe.taverna.images.ImageFiles.Stored;
import io.github.aldepe.taverna.images.ImageTrash;
import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.shared.Deletable;
import io.github.aldepe.taverna.shared.ImageId;
import io.github.aldepe.taverna.shared.Logbook;
import io.github.aldepe.taverna.shared.Logbook.Happening;
import io.github.aldepe.taverna.shared.Logbook.Line;
import io.github.aldepe.taverna.shared.UseCase;
import java.time.Clock;
import java.util.Optional;
import java.util.UUID;

/**
 * Keeps what is deleted. Each module goes on deleting its things as always, and here somebody only looks at what there was
 * before and at what has gone, so nothing of what is in the trash can come out anywhere else by mistake.
 */
@UseCase
public class ThrowAway implements Trash, CampaignTrash, ImageTrash {

    private final TrashRowsPort rows;
    private final TrashRepositoryPort trash;
    private final ImageFiles images;
    private final Clock clock;
    private final Logbook logbook;

    public ThrowAway(TrashRowsPort rows, TrashRepositoryPort trash, ImageFiles images, Clock clock, Logbook logbook) {
        this.rows = rows;
        this.trash = trash;
        this.images = images;
        this.clock = clock;
        this.logbook = logbook;
    }

    @Override
    public void keeping(Discard what, Runnable deletion) {
        var owner = what.campaign().isPresent() ? Optional.<AccountId>empty() : Optional.of(what.who());
        var parcel = keep(what.kind(), what.id(), what.name(), what.campaign(), owner, what.who(), deletion);
        images.spare(rows.imagesIn(parcel).stream().map(Stored::id).toList());
    }

    @Override
    public void keeping(CampaignId campaign, AccountId who, ImageId image, String name, Runnable deletion) {
        keeping(Discard.of(campaign, who, Deletable.IMAGE, image.value(), name), deletion);
    }

    /** Its folder stays whole, so nobody has to look for each image in it. */
    @Override
    public void keeping(CampaignId campaign, AccountId who, String name, Runnable deletion) {
        keep(Deletable.CAMPAIGN, campaign.value(), name, Optional.empty(), Optional.of(who), who, deletion);
        images.spareAllOf(campaign);
    }

    private Parcel keep(
            Deletable kind,
            UUID id,
            String name,
            Optional<CampaignId> campaign,
            Optional<AccountId> owner,
            AccountId who,
            Runnable deletion) {
        var gone = rows.watch(kind, id);
        deletion.run();
        var parcel = gone.get();
        trash.add(new Discarded(id, kind, name, campaign, owner, Optional.of(who), clock.instant()), parcel);
        logbook.write(new Line(Happening.THROWN_AWAY, Optional.of(who), campaign, Optional.of(kind), name));
        return parcel;
    }
}
