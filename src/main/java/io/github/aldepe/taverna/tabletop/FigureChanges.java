package io.github.aldepe.taverna.tabletop;

import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.tabletop.Figures.Figure;
import io.github.aldepe.taverna.tabletop.Figures.Update;

/**
 * For the module that knows more about a character than the table. It is told inside the same transaction when something
 * that is not its own doing changes one of them.
 */
public interface FigureChanges {

    /**
     * Only for the ones that have a sheet. Hurt says that somebody has lost points, also when there were none left to
     * lose. It gives back how the figure is after that, because some of its numbers depend on what has changed.
     */
    Update changed(CampaignId campaign, AccountId by, Figure before, Figure after, boolean hurt);

    /** Their turn begins in a combat, or the combat itself does. Only for the ones that have a sheet. */
    void begins(CampaignId campaign, Figure figure);

    /** It is going to be deleted, and its sheet with it if it has one. */
    void gone(CampaignId campaign, Figure figure);
}
