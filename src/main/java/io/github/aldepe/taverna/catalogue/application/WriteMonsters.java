package io.github.aldepe.taverna.catalogue.application;

import io.github.aldepe.taverna.campaigns.CampaignSeats;
import io.github.aldepe.taverna.catalogue.domain.CatalogueProblem;
import io.github.aldepe.taverna.catalogue.domain.Entry;
import io.github.aldepe.taverna.catalogue.domain.Monster;
import io.github.aldepe.taverna.images.ImageLibrary;
import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.shared.EntryId;
import io.github.aldepe.taverna.shared.ImageId;
import io.github.aldepe.taverna.shared.RefusedException;
import io.github.aldepe.taverna.shared.UseCase;
import io.github.aldepe.taverna.shared.Viewer;
import java.util.List;
import java.util.Optional;

/**
 * The monsters that somebody writes, from nothing or from another one. They belong to the account, so they are in all
 * the campaigns that this person directs. The one that it came from stays as it was.
 */
@UseCase
public class WriteMonsters {

    static final int MOST = 500;

    private final CampaignSeats seats;
    private final EntryRepositoryPort entries;
    private final ImageLibrary images;

    WriteMonsters(CampaignSeats seats, EntryRepositoryPort entries, ImageLibrary images) {
        this.seats = seats;
        this.entries = entries;
        this.images = images;
    }

    /** The web chooses the identifiers, so sending it twice, because the first answer got lost, writes only one. */
    public void add(
            CampaignId campaign, AccountId who, EntryId id, String name, Optional<EntryId> basedOn, Monster monster) {
        var dm = dm(campaign, who);
        if (entries.find(id).isPresent()) {
            own(dm, id);
            return;
        }
        if (entries.countOf(who) >= MOST) {
            throw new RefusedException(CatalogueProblem.TOO_MANY_MONSTERS);
        }
        basedOn.ifPresent(other -> visible(dm, other));
        entries.save(List.of(Entry.own(id, name, who, basedOn, monster)));
    }

    /** The version is the one that was on the screen, so that nobody undoes what they have not seen. */
    public void edit(CampaignId campaign, AccountId who, EntryId id, String name, Monster monster, int version) {
        var entry = own(dm(campaign, who), id);
        if (entry.mustBeOwn().version() != version) {
            throw new RefusedException(CatalogueProblem.ENTRY_CHANGED);
        }
        entries.save(List.of(entry.written(name, monster)));
    }

    /** The creatures that came out of it stay on the map, with their numbers. */
    public void delete(CampaignId campaign, AccountId who, EntryId id) {
        var entry = own(dm(campaign, who), id);
        entries.delete(id);
        entry.mustBeOwn().face().ifPresent(images::delete);
    }

    /** Its own image, instead of a drawing. */
    public ImageId putFace(CampaignId campaign, AccountId who, EntryId id, byte[] image) {
        var entry = own(dm(campaign, who), id);
        var face = images.keepFace(who, entry.name(), image);
        change(entry, Optional.of(face));
        return face;
    }

    public void takeFaceAway(CampaignId campaign, AccountId who, EntryId id) {
        change(own(dm(campaign, who), id), Optional.empty());
    }

    private void change(Entry entry, Optional<ImageId> face) {
        entries.save(List.of(entry.withFace(face)));
        entry.mustBeOwn().face().ifPresent(images::delete);
    }

    private Viewer dm(CampaignId campaign, AccountId who) {
        seats.asDm(campaign, who);
        return new Viewer(who, true);
    }

    private Entry visible(Viewer dm, EntryId id) {
        return entries.find(id)
                .filter(entry -> entry.visibleTo(dm))
                .orElseThrow(() -> new RefusedException(CatalogueProblem.ENTRY_NOT_FOUND));
    }

    private Entry own(Viewer dm, EntryId id) {
        var entry = visible(dm, id);
        entry.mustBeOwn();
        return entry;
    }
}
