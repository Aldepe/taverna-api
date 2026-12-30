package io.github.aldepe.taverna.catalogue.infrastructure.view;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonInclude.Include;
import io.github.aldepe.taverna.catalogue.domain.Entry;
import io.github.aldepe.taverna.catalogue.domain.EntryKind;
import io.github.aldepe.taverna.catalogue.domain.EntrySource;
import io.github.aldepe.taverna.catalogue.domain.Equipment;
import io.github.aldepe.taverna.catalogue.domain.HeroSheet;
import io.github.aldepe.taverna.catalogue.domain.MagicItem;
import io.github.aldepe.taverna.catalogue.domain.Monster;
import io.github.aldepe.taverna.catalogue.domain.Origin;
import io.github.aldepe.taverna.catalogue.domain.Origin.EntryLanguage;
import io.github.aldepe.taverna.catalogue.domain.Origin.Own;
import io.github.aldepe.taverna.catalogue.domain.Origin.Published;
import io.github.aldepe.taverna.catalogue.domain.Rule;
import io.github.aldepe.taverna.catalogue.domain.Sheet;
import io.github.aldepe.taverna.catalogue.domain.Spell;
import io.github.aldepe.taverna.rulebook.Background;
import io.github.aldepe.taverna.rulebook.Feat;
import io.github.aldepe.taverna.rulebook.HeroClass;
import io.github.aldepe.taverna.rulebook.HeroOption;
import io.github.aldepe.taverna.rulebook.Species;
import io.github.aldepe.taverna.rulebook.Subclass;
import io.github.aldepe.taverna.shared.EntryId;
import io.github.aldepe.taverna.shared.ImageId;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema.RequiredMode;
import java.time.Instant;
import java.util.UUID;
import java.util.function.Function;

@JsonInclude(Include.NON_NULL)
@Schema(description = "Something of the catalogue with all of its sheet, which is the one of its kind")
public record EntryView(
        @Schema(requiredMode = RequiredMode.REQUIRED) UUID id,

        @Schema(requiredMode = RequiredMode.REQUIRED, enumAsRef = true)
        EntryKind kind,

        @Schema(requiredMode = RequiredMode.REQUIRED) String name,

        @Schema(requiredMode = RequiredMode.REQUIRED, description = "Empty when nobody has written it")
        String english,

        @Schema(description = "When it has been published") PublishedView published,

        @Schema(description = "When it belongs to whoever asks")
        OwnView own,

        MonsterView monster,
        SpellView spell,
        EquipmentView equipment,
        MagicItemView magicItem,
        RuleView rule,
        HeroClassView heroClass,
        SubclassView subclass,
        SpeciesView species,
        BackgroundView background,
        FeatView feat) {

    @JsonInclude(Include.NON_NULL)
    @Schema(description = "Where it comes from")
    public record PublishedView(
            @Schema(requiredMode = RequiredMode.REQUIRED, enumAsRef = true)
            EntrySource source,

            @Schema(description = "Which of its books, when it has several")
            String book,

            @Schema(requiredMode = RequiredMode.REQUIRED) String originalId,

            @Schema(requiredMode = RequiredMode.REQUIRED, description = "The year of the rules")
            String ruleset,

            @Schema(requiredMode = RequiredMode.REQUIRED) String version,

            @Schema(requiredMode = RequiredMode.REQUIRED, enumAsRef = true)
            EntryLanguage language,

            @Schema(requiredMode = RequiredMode.REQUIRED) String licence,
            @Schema(description = "Of the document") Integer page,
            @Schema(requiredMode = RequiredMode.REQUIRED) Instant syncedAt) {}

    @JsonInclude(Include.NON_NULL)
    public record OwnView(
            @Schema(description = "The one that it came from, if it is still there")
            UUID basedOn,

            @Schema(description = "Its own image, instead of the drawing")
            UUID face,

            @Schema(requiredMode = RequiredMode.REQUIRED, description = "To send back when it is edited")
            int version) {}

    public static EntryView of(Entry entry) {
        var sheet = entry.sheet();
        return new EntryView(
                entry.id().value(),
                entry.kind(),
                entry.name(),
                entry.english(),
                published(entry.origin()),
                own(entry.origin()),
                sheet instanceof Monster monster ? MonsterView.of(monster) : null,
                sheet instanceof Spell spell ? SpellView.of(spell) : null,
                sheet instanceof Equipment thing ? EquipmentView.of(thing) : null,
                sheet instanceof MagicItem item ? MagicItemView.of(item) : null,
                sheet instanceof Rule rule ? RuleView.of(rule) : null,
                option(sheet, HeroClass.class, HeroClassView::of),
                option(sheet, Subclass.class, SubclassView::of),
                option(sheet, Species.class, SpeciesView::of),
                option(sheet, Background.class, BackgroundView::of),
                option(sheet, Feat.class, FeatView::of));
    }

    private static <T extends HeroOption, V> V option(Sheet sheet, Class<T> kind, Function<T, V> how) {
        return sheet instanceof HeroSheet(var it) && kind.isInstance(it) ? how.apply(kind.cast(it)) : null;
    }

    private static PublishedView published(Origin origin) {
        return origin instanceof Published it
                ? new PublishedView(
                        it.source(),
                        it.from().book().isEmpty() ? null : it.from().book(),
                        it.originalId(),
                        it.ruleset(),
                        it.version(),
                        it.language(),
                        it.licence(),
                        it.page().orElse(null),
                        it.syncedAt())
                : null;
    }

    private static OwnView own(Origin origin) {
        return origin instanceof Own it
                ? new OwnView(
                        it.basedOn().map(EntryId::value).orElse(null),
                        it.face().map(ImageId::value).orElse(null),
                        it.version())
                : null;
    }
}
