package io.github.aldepe.taverna.story.domain;

import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.shared.ImageId;
import io.github.aldepe.taverna.shared.PageId;
import io.github.aldepe.taverna.shared.Viewer;
import java.util.Objects;
import java.util.Optional;

/**
 * A page of the story of a campaign. Its place is the one among the pages of its kind that are in the same one. The
 * version changes with its cover, which is what two people could be editing at once.
 */
public record Page(
        PageId id,
        CampaignId campaign,
        PageKind kind,
        Cover cover,
        Optional<ImageId> picture,
        Optional<PageId> parent,
        int place,
        Readers readers,
        int version) {

    public Page {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(campaign, "campaign");
        Objects.requireNonNull(kind, "kind");
        Objects.requireNonNull(picture, "picture");
        Objects.requireNonNull(parent, "parent");
        Objects.requireNonNull(readers, "readers");
        cover.mustFit(kind);
    }

    /** Nobody but the DM knows about it yet. */
    public static Page begun(
            PageId id, CampaignId campaign, PageKind kind, String title, Optional<PageId> parent, int place) {
        return new Page(id, campaign, kind, Cover.of(kind, title), Optional.empty(), parent, place, Readers.NOBODY, 0);
    }

    public Page covered(Cover newCover) {
        return new Page(id, campaign, kind, newCover, picture, parent, place, readers, version + 1);
    }

    public Page pictured(Optional<ImageId> newPicture) {
        return new Page(id, campaign, kind, cover, newPicture, parent, place, readers, version);
    }

    public Page in(Optional<PageId> newParent, int newPlace) {
        return new Page(id, campaign, kind, cover, picture, newParent, newPlace, readers, version);
    }

    public Page shownTo(Readers newReaders) {
        return new Page(id, campaign, kind, cover, picture, parent, place, newReaders, version);
    }

    public boolean visibleTo(Viewer viewer) {
        return viewer.dm() || readers.include(viewer.account());
    }
}
