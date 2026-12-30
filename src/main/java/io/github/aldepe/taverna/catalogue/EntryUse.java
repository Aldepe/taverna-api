package io.github.aldepe.taverna.catalogue;

import io.github.aldepe.taverna.shared.EntryId;

/** For the modules that would lose something if an entry was deleted. */
public interface EntryUse {

    boolean isUsing(EntryId entry);
}
