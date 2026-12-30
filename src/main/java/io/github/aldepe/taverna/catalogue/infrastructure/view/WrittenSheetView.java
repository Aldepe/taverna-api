package io.github.aldepe.taverna.catalogue.infrastructure.view;

import io.github.aldepe.taverna.catalogue.domain.HeroSheet;
import io.github.aldepe.taverna.catalogue.domain.Sheet;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;

@Schema(description = "What somebody has written by themself. Only one of these")
public record WrittenSheetView(
        @Valid SubclassView subclass,
        @Valid SpeciesView species,
        @Valid BackgroundView background,
        @Valid FeatView feat,
        @Valid SpellView spell,
        @Valid EquipmentView equipment,
        @Valid MagicItemView magicItem) {

    /** Empty when there is none, or when there are several. */
    public Optional<Sheet> toSheet() {
        List<Sheet> sheets = Stream.of(
                        Optional.ofNullable(subclass).<Sheet>map(it -> new HeroSheet(it.toSubclass())),
                        Optional.ofNullable(species).<Sheet>map(it -> new HeroSheet(it.toSpecies())),
                        Optional.ofNullable(background).<Sheet>map(it -> new HeroSheet(it.toBackground())),
                        Optional.ofNullable(feat).<Sheet>map(it -> new HeroSheet(it.toFeat())),
                        Optional.ofNullable(spell).<Sheet>map(SpellView::toSpell),
                        Optional.ofNullable(equipment).<Sheet>map(EquipmentView::toEquipment),
                        Optional.ofNullable(magicItem).<Sheet>map(MagicItemView::toMagicItem))
                .flatMap(Optional::stream)
                .toList();
        return sheets.size() == 1 ? Optional.of(sheets.getFirst()) : Optional.empty();
    }
}
