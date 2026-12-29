package io.github.aldepe.taverna.images;

import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.ImageId;

/**
 * For the modules that show images to the players. The DM can see all the ones of the campaign, and a player only the
 * ones that some module is showing them right now.
 */
public interface ImageAudience {
    boolean shows(ImageId image, AccountId player);
}
