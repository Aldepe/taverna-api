package io.github.aldepe.taverna.story.domain;

import io.github.aldepe.taverna.shared.PageId;
import io.github.aldepe.taverna.shared.Viewer;
import java.util.Map;

/** Who can read some pages, to know what to do with what points at them. */
public record Shown(Map<PageId, Readers> readers) {

    public Shown {
        readers = Map.copyOf(readers);
    }

    /** The DM also knows the ones that have been deleted, because they are still in some texts. */
    public boolean has(PageId page) {
        return readers.containsKey(page);
    }

    public boolean to(Viewer viewer, PageId page) {
        return viewer.dm() || readers.getOrDefault(page, Readers.NOBODY).include(viewer.account());
    }
}
