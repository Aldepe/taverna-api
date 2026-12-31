package io.github.aldepe.taverna.archive;

import io.github.aldepe.taverna.campaigns.CampaignTrash;

/** What is deleted goes away for good, for the tests that do not care about where it goes. */
public final class NoTrash {

    public static final Trash NO_TRASH = (what, deletion) -> deletion.run();
    public static final CampaignTrash NO_TRASH_FOR_CAMPAIGNS = (campaign, who, name, deletion) -> deletion.run();

    private NoTrash() {}
}
