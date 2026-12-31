package io.github.aldepe.taverna.archive.application;

import io.github.aldepe.taverna.archive.domain.Parcel;
import io.github.aldepe.taverna.archive.domain.SavedCampaign.Contents;
import io.github.aldepe.taverna.archive.domain.SavedCampaign.Person;
import io.github.aldepe.taverna.images.ImageFiles.Stored;
import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.CampaignId;
import java.util.List;
import java.util.Set;

/** The rows of a whole campaign. */
public interface CampaignRowsPort {

    /**
     * Everything that is in the campaign and everything that it needs to be understood somewhere else, such as the
     * monsters that its DM has written. Of the people, only their names.
     */
    Parcel read(CampaignId campaign);

    String nameOf(Parcel parcel);

    List<Person> peopleIn(Parcel parcel);

    Contents contentsOf(Parcel parcel);

    List<Stored> imagesIn(Parcel parcel);

    /** The last migration of this database. */
    int schema();

    /** The same rows as they would be now, when they are from an older version. */
    RowSource modernised(RowSource rows, int schema);

    /**
     * Writes them as another campaign, with other identifiers, so that they have nothing to do with the ones that they
     * came from.
     *
     * @param dm who brings it, and directs it from now on
     * @param players who else of the ones that were in it comes back. What was of the others stays without an owner
     */
    Planted plant(RowSource rows, AccountId dm, Set<AccountId> players);

    /** The new campaign, and what each image was called and is called now. */
    record Planted(CampaignId campaign, List<Moved> images) {}

    record Moved(Stored before, Stored now) {}
}
