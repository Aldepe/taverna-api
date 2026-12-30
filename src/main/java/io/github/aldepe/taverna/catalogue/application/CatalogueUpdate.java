package io.github.aldepe.taverna.catalogue.application;

import io.github.aldepe.taverna.catalogue.application.ContentProviderPort.ProviderException;
import io.github.aldepe.taverna.catalogue.domain.EntrySource;
import io.github.aldepe.taverna.catalogue.domain.SourceState.SourceTrouble;
import java.lang.System.Logger;
import java.lang.System.Logger.Level;

/**
 * Brings to the catalogue what a source has. It can take minutes, so it is not one transaction: what has already arrived
 * stays, also when the rest does not come.
 */
public class CatalogueUpdate {

    private static final Logger LOG = System.getLogger(CatalogueUpdate.class.getName());
    private static final int AT_ONCE = 20;

    private final KeepUpToDate keep;

    public CatalogueUpdate(KeepUpToDate keep) {
        this.keep = keep;
    }

    /** Reads all of it again, unless it is the same as the last time. */
    public void takeAll(ContentProviderPort provider) {
        var edition = provider.edition().orElseThrow();
        if (keep.hasEdition(provider.source(), edition)) {
            return;
        }
        keep.begin(provider.source());
        run(provider.source(), () -> {
            var everything = provider.read(provider.list());
            keep.keep(everything);
            keep.done(provider.source(), edition, everything.size());
        });
    }

    /** Only what is not here yet. Somebody has already said that it begins. */
    public void takeWhatIsMissing(ContentProviderPort provider) {
        run(provider.source(), () -> {
            var missing = keep.missing(provider.list());
            for (var start = 0; start < missing.size(); start += AT_ONCE) {
                keep.keep(provider.read(missing.subList(start, Math.min(missing.size(), start + AT_ONCE))));
            }
            keep.done(provider.source(), provider.edition().orElse(""), missing.size());
        });
    }

    /** Whatever happens, the catalogue goes on as it was, and this only writes down why. */
    private void run(EntrySource source, Runnable work) {
        try {
            work.run();
        } catch (ProviderException e) {
            LOG.log(Level.WARNING, () -> "The catalogue could not be updated from " + source + ": " + e.getMessage());
            keep.failed(source, e.trouble());
        } catch (RuntimeException e) {
            LOG.log(Level.ERROR, "The catalogue could not be updated from " + source, e);
            keep.failed(source, SourceTrouble.NOT_UNDERSTOOD);
        }
    }
}
