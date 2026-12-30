package io.github.aldepe.taverna.tabletop;

import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.tabletop.Figures.Figure;

/**
 * For the module that knows more about a character than the table. It is told inside the same transaction when something
 * that is not its own doing has changed one that has a sheet.
 */
public interface FigureChanges {

    /** Hurt says that somebody has lost points, also when there were none left to lose. */
    void changed(CampaignId campaign, AccountId by, Figure before, Figure after, boolean hurt);

    /** It is going to be deleted, and its sheet with it. */
    void gone(CampaignId campaign, Figure figure);
}
