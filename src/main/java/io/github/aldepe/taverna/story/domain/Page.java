package io.github.aldepe.taverna.story.domain;

import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.shared.ImageId;
import io.github.aldepe.taverna.shared.PageId;
import io.github.aldepe.taverna.shared.RefusedException;
import io.github.aldepe.taverna.shared.Viewer;
import java.util.Objects;
import java.util.Optional;

/**
 * A page of the story of a campaign. Its place is the one among the pages of its kind that are in the same one. The
 * version changes with its cover, which is what two people could be editing at once. The subject is there when it is about
 * something of the catalogue.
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
        Optional<Subject> subject,
        int version) {

    public Page {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(campaign, "campaign");
        Objects.requireNonNull(kind, "kind");
        Objects.requireNonNull(picture, "picture");
        Objects.requireNonNull(parent, "parent");
        Objects.requireNonNull(readers, "readers");
        Objects.requireNonNull(subject, "subject");
        if (kind.isOnlyForTheDm() && !readers.equals(Readers.NOBODY)) {
            throw new RefusedException(StoryProblem.NEVER_SHOWN);
        }
        cover.mustFit(kind);
    }

    /** Nobody but the DM knows about it yet. */
    public static Page begun(
            PageId id, CampaignId campaign, PageKind kind, String title, Optional<PageId> parent, int place) {
        return new Page(
                id,
                campaign,
                kind,
                Cover.of(kind, title),
                Optional.empty(),
                parent,
                place,
                Readers.NOBODY,
                Optional.empty(),
                0);
    }

    public Page covered(Cover newCover) {
        return new Page(id, campaign, kind, newCover, picture, parent, place, readers, subject, version + 1);
    }

    public Page pictured(Optional<ImageId> newPicture) {
        return new Page(id, campaign, kind, cover, newPicture, parent, place, readers, subject, version);
    }

    public Page in(Optional<PageId> newParent, int newPlace) {
        return new Page(id, campaign, kind, cover, picture, newParent, newPlace, readers, subject, version);
    }

    public Page shownTo(Readers newReaders) {
        return new Page(id, campaign, kind, cover, picture, parent, place, newReaders, subject, version);
    }

    public Page about(Optional<Subject> newSubject) {
        return new Page(id, campaign, kind, cover, picture, parent, place, readers, newSubject, version);
    }

    public boolean visibleTo(Viewer viewer) {
        return viewer.dm() || readers.include(viewer.account());
    }
}
