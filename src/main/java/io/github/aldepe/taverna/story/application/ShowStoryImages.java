package io.github.aldepe.taverna.story.application;

import io.github.aldepe.taverna.images.ImageAudience;
import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.ImageId;
import io.github.aldepe.taverna.shared.UseCase;

/** Tells the images which ones are in the diary of a player. */
@UseCase
public class ShowStoryImages implements ImageAudience {

    private final PageRepositoryPort pages;

    public ShowStoryImages(PageRepositoryPort pages) {
        this.pages = pages;
    }

    @Override
    public boolean shows(ImageId image, AccountId player) {
        return pages.shows(image, player);
    }
}
