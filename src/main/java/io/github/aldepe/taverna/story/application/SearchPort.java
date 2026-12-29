package io.github.aldepe.taverna.story.application;

import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.shared.Viewer;
import io.github.aldepe.taverna.story.domain.Found;
import java.util.List;

/** Looks for words among what somebody can see. What they cannot see is not found, and not found and then hidden. */
public interface SearchPort {

    /** All the words have to be there, or others that begin like them. The best results go first. */
    List<Found> look(CampaignId campaign, Viewer viewer, List<String> words);
}
