package io.github.aldepe.taverna.catalogue.domain;

import io.github.aldepe.taverna.catalogue.domain.Origin.Own;
import io.github.aldepe.taverna.catalogue.domain.Origin.Published;
import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.EntryId;
import io.github.aldepe.taverna.shared.ImageId;
import io.github.aldepe.taverna.shared.RefusedException;
import io.github.aldepe.taverna.shared.Texts;
import java.util.Objects;
import java.util.Optional;

/** Something of the catalogue: its names, its sheet and where it comes from. */
public record Entry(EntryId id, String name, String english, Origin origin, Sheet sheet) {

    public static final int MAX_NAME_LENGTH = 120;
    /** The monsters of a person go on a medal, with a number behind when there are several. */
    public static final int MAX_OWN_NAME_LENGTH = 36;

    public Entry {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(origin, "origin");
        Objects.requireNonNull(sheet, "sheet");
        var goesOnAMedal = origin instanceof Own && sheet instanceof Monster;
        name = Texts.name(name, goesOnAMedal ? MAX_OWN_NAME_LENGTH : MAX_NAME_LENGTH, CatalogueProblem.ENTRY_NOT_VALID);
        english = english.isBlank() ? "" : Texts.name(english, MAX_NAME_LENGTH, CatalogueProblem.ENTRY_NOT_VALID);
    }

    public static Entry published(String name, String english, Published origin, Sheet sheet) {
        return new Entry(origin.idFor(sheet.kind()), name, english, origin, sheet);
    }

    public static Entry own(EntryId id, String name, AccountId owner, Optional<EntryId> basedOn, Sheet sheet) {
        return new Entry(id, name, "", new Own(owner, basedOn, Optional.empty(), 0), sheet);
    }

    public EntryKind kind() {
        return sheet.kind();
    }

    /** A player does not see the monsters, and nobody sees what the DM of another campaign has written. */
    public boolean visibleTo(Reader reader) {
        var isOfThisCampaign = switch (origin) {
            case Published published -> true;
            case Own own -> own.owner().equals(reader.dm());
        };
        return isOfThisCampaign && reader.canKnowAbout(kind());
    }

    public Entry written(String newName, Sheet newSheet) {
        var own = mustBeOwn();
        if (newSheet.kind() != kind()) {
            throw new RefusedException(CatalogueProblem.ENTRY_NOT_VALID);
        }
        return new Entry(
                id, newName, english, new Own(own.owner(), own.basedOn(), own.face(), own.version() + 1), newSheet);
    }

    public Entry withFace(Optional<ImageId> face) {
        var own = mustBeOwn();
        return new Entry(id, name, english, new Own(own.owner(), own.basedOn(), face, own.version()), sheet);
    }

    public Own mustBeOwn() {
        if (origin instanceof Own own) {
            return own;
        }
        throw new RefusedException(CatalogueProblem.ENTRY_NOT_YOURS);
    }
}
