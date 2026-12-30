package io.github.aldepe.taverna.catalogue.infrastructure.source;

import static io.github.aldepe.taverna.platform.WithTransaction.afterCommit;

import io.github.aldepe.taverna.catalogue.application.CatalogueUpdate;
import io.github.aldepe.taverna.catalogue.application.ContentProviderPort;
import io.github.aldepe.taverna.catalogue.application.KeepUpToDate;
import io.github.aldepe.taverna.catalogue.application.UpdatesPort;
import io.github.aldepe.taverna.catalogue.domain.CatalogueProblem;
import io.github.aldepe.taverna.catalogue.domain.SourceId;
import io.github.aldepe.taverna.shared.RefusedException;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.DisposableBean;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

/**
 * Puts the documents in the database before anybody can ask for anything, and from time to time looks at whether the
 * public API has something new. That is done aside, one thing at a time.
 */
@Component
class Librarian implements ApplicationRunner, UpdatesPort, DisposableBean {

    private static final Logger LOG = LoggerFactory.getLogger(Librarian.class);
    private static final int FIRST_LOOK = 1;
    private static final int HOURS_BETWEEN_LOOKS = 6 * 60;

    private final List<SpanishDocument> documents;
    private final Optional<PublicApi> api;
    private final OpenBooks books;
    private final CatalogueUpdate update;
    private final KeepUpToDate keep;
    private final ScheduledExecutorService aside = new ScheduledThreadPoolExecutor(
            1, Thread.ofPlatform().name("catalogue").daemon().factory());

    Librarian(
            List<SpanishDocument> documents,
            Optional<PublicApi> api,
            OpenBooks books,
            CatalogueUpdate update,
            KeepUpToDate keep) {
        this.documents = List.copyOf(documents);
        this.api = api;
        this.books = books;
        this.update = update;
        this.keep = keep;
    }

    @Override
    public void run(ApplicationArguments arguments) {
        keep.forgetInterrupted();
        documents.forEach(update::takeAll);
        api.ifPresent(it -> aside.scheduleWithFixedDelay(
                () -> lookIfItIsTime(it), FIRST_LOOK, HOURS_BETWEEN_LOOKS, TimeUnit.MINUTES));
    }

    private void lookIfItIsTime(PublicApi it) {
        try {
            if (keep.isOld(it.source())) {
                keep.begin(it.source());
                update.takeWhatIsMissing(it);
            }
        } catch (RuntimeException e) {
            // If this one got out, there would never be another time.
            LOG.warn("The catalogue could not look for what is new", e);
        }
    }

    @Override
    public void ask(SourceId source) {
        var asked = api.<ContentProviderPort>map(it -> it)
                .filter(it -> it.source().equals(source))
                .or(() -> books.provider(source))
                .orElseThrow(() -> new RefusedException(CatalogueProblem.NOBODY_TO_ASK));
        keep.begin(source);
        afterCommit(() -> aside.execute(() -> update.takeWhatIsMissing(asked)));
    }

    @Override
    public void destroy() {
        aside.shutdownNow();
    }
}
