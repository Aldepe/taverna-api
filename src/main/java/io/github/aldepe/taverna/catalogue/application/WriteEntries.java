package io.github.aldepe.taverna.catalogue.application;

import io.github.aldepe.taverna.archive.Trash;
import io.github.aldepe.taverna.archive.Trash.Discard;
import io.github.aldepe.taverna.catalogue.EntryUse;
import io.github.aldepe.taverna.catalogue.domain.CatalogueProblem;
import io.github.aldepe.taverna.catalogue.domain.Entry;
import io.github.aldepe.taverna.catalogue.domain.Sheet;
import io.github.aldepe.taverna.images.ImageLibrary;
import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.shared.Deletable;
import io.github.aldepe.taverna.shared.EntryId;
import io.github.aldepe.taverna.shared.ImageId;
import io.github.aldepe.taverna.shared.RefusedException;
import io.github.aldepe.taverna.shared.UseCase;
import java.util.List;
import java.util.Optional;

/**
 * What a DM writes, from nothing or from something else: a monster, a subclass, a spell... It belongs to the account, so
 * it is in all the campaigns that this person directs. The one that it came from stays as it was.
 */
@UseCase
public class WriteEntries {

    static final int MOST = 2000;

    private final Shelves shelves;
    private final EntryRepositoryPort entries;
    private final ImageLibrary images;
    private final List<EntryUse> others;
    private final Trash trash;

    WriteEntries(
            Shelves shelves, EntryRepositoryPort entries, ImageLibrary images, List<EntryUse> others, Trash trash) {
        this.shelves = shelves;
        this.entries = entries;
        this.images = images;
        this.others = List.copyOf(others);
        this.trash = trash;
    }

    /** The web chooses the identifiers, so sending it twice, because the first answer got lost, writes only one. */
    public void add(
            CampaignId campaign, AccountId who, EntryId id, String name, Optional<EntryId> basedOn, Sheet sheet) {
        var dm = shelves.dm(campaign, who);
        if (entries.find(id).isPresent()) {
            shelves.findOwn(id, dm);
            return;
        }
        if (entries.countOf(who) >= MOST) {
            throw new RefusedException(CatalogueProblem.TOO_MANY_ENTRIES);
        }
        basedOn.ifPresent(other -> shelves.find(other, dm));
        entries.save(List.of(Entry.own(id, name, who, basedOn, sheet)));
    }

    /** The version is the one that was on the screen, so that nobody undoes what they have not seen. */
    public void edit(CampaignId campaign, AccountId who, EntryId id, String name, Sheet sheet, int version) {
        var entry = shelves.findOwn(id, shelves.dm(campaign, who));
        if (entry.mustBeOwn().version() != version) {
            throw new RefusedException(CatalogueProblem.ENTRY_CHANGED);
        }
        entries.save(List.of(entry.written(name, sheet)));
    }

    /**
     * The creatures that came out of a monster stay on the map, with their numbers. A character would lose what it is, so
     * what somebody is using cannot be deleted.
     */
    public void delete(CampaignId campaign, AccountId who, EntryId id) {
        var entry = shelves.findOwn(id, shelves.dm(campaign, who));
        if (others.stream().anyMatch(module -> module.isUsing(id))) {
            throw new RefusedException(CatalogueProblem.ENTRY_IN_USE);
        }
        var what = new Discard(Optional.empty(), who, Deletable.ENTRY, id.value(), entry.name());
        trash.keeping(what, () -> {
            entries.delete(id);
            entry.mustBeOwn().face().ifPresent(images::delete);
        });
    }

    /** Its own image, instead of a drawing. */
    public ImageId putFace(CampaignId campaign, AccountId who, EntryId id, byte[] image) {
        var entry = shelves.findOwn(id, shelves.dm(campaign, who));
        var face = images.keepFace(who, entry.name(), image);
        change(entry, Optional.of(face));
        return face;
    }

    public void takeFaceAway(CampaignId campaign, AccountId who, EntryId id) {
        change(shelves.findOwn(id, shelves.dm(campaign, who)), Optional.empty());
    }

    private void change(Entry entry, Optional<ImageId> face) {
        entries.save(List.of(entry.withFace(face)));
        entry.mustBeOwn().face().ifPresent(images::delete);
    }
}
