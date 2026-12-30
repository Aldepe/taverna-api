package io.github.aldepe.taverna.catalogue.application;

import io.github.aldepe.taverna.catalogue.domain.Book;
import io.github.aldepe.taverna.catalogue.domain.CatalogueProblem;
import io.github.aldepe.taverna.catalogue.domain.SourceState;
import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.shared.RefusedException;
import io.github.aldepe.taverna.shared.UseCase;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * The books with an open licence. A DM says which ones they want, and they are in all of their campaigns. The first time
 * that somebody wants one, it is brought here, and it is already here for the others.
 */
@UseCase
public class ChooseBooks {

    private final Shelves shelves;
    private final BookshopPort shop;
    private final BookRepositoryPort books;
    private final EntryRepositoryPort entries;
    private final SourceRepositoryPort sources;
    private final UpdatesPort updates;

    ChooseBooks(
            Shelves shelves,
            BookshopPort shop,
            BookRepositoryPort books,
            EntryRepositoryPort entries,
            SourceRepositoryPort sources,
            UpdatesPort updates) {
        this.shelves = shelves;
        this.shop = shop;
        this.books = books;
        this.entries = entries;
        this.sources = sources;
        this.updates = updates;
    }

    /** The players only see the ones that their DM has chosen, to know who has written what they read. */
    public List<OnTheShelf> read(CampaignId campaign, AccountId who) {
        var reader = shelves.member(campaign, who);
        var chosen = books.of(reader.dm());
        var here = entries.countOfEachBook();
        return shop.all().stream()
                .filter(book -> reader.isTheDm() || chosen.contains(book.id()))
                .map(book -> new OnTheShelf(
                        book, chosen.contains(book.id()), here.getOrDefault(book.id(), 0), sources.find(book.source())))
                .toList();
    }

    /** If it is not here, somebody goes for it. Asking again also does it when the last time did not work. */
    public void add(CampaignId campaign, AccountId who, String book) {
        var dm = shelves.dm(campaign, who).dm();
        var wanted = find(book);
        books.add(dm, wanted.id());
        if (sources.find(wanted.source()).filter(ChooseBooks::isOnItsWay).isEmpty()) {
            updates.ask(wanted.source());
        }
    }

    private static boolean isOnItsWay(SourceState state) {
        return state.isRunning() || state.succeededAt().isPresent();
    }

    /** What a character already has from it stays with them. */
    public void remove(CampaignId campaign, AccountId who, String book) {
        books.remove(shelves.dm(campaign, who).dm(), find(book).id());
    }

    private Book find(String id) {
        return shop.all().stream()
                .filter(book -> book.id().equals(id))
                .findFirst()
                .orElseThrow(() -> new RefusedException(CatalogueProblem.BOOK_NOT_FOUND));
    }

    /** With how many of its entries have already arrived. */
    public record OnTheShelf(Book book, boolean isChosen, int here, Optional<SourceState> state) {

        public OnTheShelf {
            Objects.requireNonNull(book, "book");
            Objects.requireNonNull(state, "state");
        }
    }
}
