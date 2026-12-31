package io.github.aldepe.taverna.logbook.application;

import io.github.aldepe.taverna.logbook.domain.Written;
import io.github.aldepe.taverna.shared.AccountId;
import java.util.List;
import java.util.OptionalLong;

public interface LogbookPort {

    /**
     * The newest first. The names of what has been deleted in a campaign can be a secret of its DM, so only they get them.
     *
     * @param before the last one that they already have
     */
    List<Written> read(AccountId reader, OptionalLong before, int most);
}
