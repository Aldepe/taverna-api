package io.github.aldepe.taverna.story.application;

import io.github.aldepe.taverna.images.ImageLibrary;
import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.shared.ImageId;
import io.github.aldepe.taverna.shared.RefusedException;
import io.github.aldepe.taverna.shared.UseCase;
import io.github.aldepe.taverna.story.domain.Page;
import io.github.aldepe.taverna.story.domain.PageId;
import io.github.aldepe.taverna.story.domain.StoryProblem;
import java.util.Optional;

/** The picture on top of a page. A person has one of the images of the tokens, and everything else has its own. */
@UseCase
public class ChangePicture {

    private final Scribe scribe;
    private final PageRepositoryPort pages;
    private final ImageLibrary images;

    ChangePicture(Scribe scribe, PageRepositoryPort pages, ImageLibrary images) {
        this.scribe = scribe;
        this.pages = pages;
        this.images = images;
    }

    public void upload(CampaignId campaign, AccountId who, PageId id, byte[] picture, byte[] small) {
        scribe.turnOfDm(campaign, who);
        var page = scribe.page(campaign, id);
        mustHaveAFace(page, false);
        var image = images.keepPicture(campaign, nameOf(page), picture, small);
        change(page, Optional.of(image));
    }

    public void chooseFace(CampaignId campaign, AccountId who, PageId id, ImageId image) {
        scribe.turnOfDm(campaign, who);
        var page = scribe.page(campaign, id);
        mustHaveAFace(page, true);
        images.checkToken(campaign, image);
        change(page, Optional.of(image));
    }

    public void remove(CampaignId campaign, AccountId who, PageId id) {
        scribe.turnOfDm(campaign, who);
        change(scribe.page(campaign, id), Optional.empty());
    }

    private void change(Page page, Optional<ImageId> picture) {
        scribe.change(page, () -> pages.save(page.pictured(picture)));
        page.picture().filter(old -> !page.kind().hasAFace()).ifPresent(images::delete);
    }

    private static void mustHaveAFace(Page page, boolean face) {
        if (page.kind().hasAFace() != face) {
            throw new RefusedException(StoryProblem.PAGE_NOT_VALID);
        }
    }

    /** Only to recognise it in the database, where the names are shorter than a title. */
    static String nameOf(Page page) {
        var title = page.cover().title();
        return title.substring(0, Math.min(title.length(), 80));
    }
}
