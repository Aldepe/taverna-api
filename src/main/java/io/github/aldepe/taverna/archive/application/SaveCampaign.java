package io.github.aldepe.taverna.archive.application;

import io.github.aldepe.taverna.archive.domain.SavedCampaign;
import io.github.aldepe.taverna.campaigns.CampaignSeats;
import io.github.aldepe.taverna.images.ImageFiles;
import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.shared.Logbook;
import io.github.aldepe.taverna.shared.Logbook.Happening;
import io.github.aldepe.taverna.shared.Logbook.Line;
import io.github.aldepe.taverna.shared.UseCase;
import java.nio.file.Path;
import java.time.Clock;

/** Puts a whole campaign in a file that only its DM can ask for. */
@UseCase
public class SaveCampaign {

    private final CampaignSeats seats;
    private final CampaignRowsPort rows;
    private final CampaignFilePort files;
    private final ImageFiles images;
    private final Clock clock;
    private final Logbook logbook;

    public SaveCampaign(
            CampaignSeats seats,
            CampaignRowsPort rows,
            CampaignFilePort files,
            ImageFiles images,
            Clock clock,
            Logbook logbook) {
        this.seats = seats;
        this.rows = rows;
        this.files = files;
        this.images = images;
        this.clock = clock;
        this.logbook = logbook;
    }

    /** @param taverna the version that is running, for whoever looks into the file */
    public SavedCampaign execute(CampaignId campaign, AccountId who, String taverna, Path into) {
        seats.asDm(campaign, who);
        var saved = write(rows, images, campaign, taverna, into);
        logbook.write(Line.in(campaign, Happening.CAMPAIGN_SAVED, who));
        return saved;
    }

    /** The same from another database. Whoever asks for it has to know that they can. */
    public SavedCampaign from(
            CampaignRowsPort other, ImageFiles pictures, CampaignId campaign, String taverna, Path into) {
        return write(other, pictures, campaign, taverna, into);
    }

    private SavedCampaign write(
            CampaignRowsPort from, ImageFiles pictures, CampaignId campaign, String taverna, Path into) {
        var parcel = from.read(campaign);
        var about = new SavedCampaign(
                campaign,
                from.nameOf(parcel),
                taverna,
                from.schema(),
                clock.instant(),
                from.peopleIn(parcel),
                from.contentsOf(parcel),
                true);
        files.write(into, about, parcel, from.imagesIn(parcel), pictures);
        return about;
    }
}
