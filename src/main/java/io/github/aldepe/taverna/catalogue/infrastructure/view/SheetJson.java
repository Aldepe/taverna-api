package io.github.aldepe.taverna.catalogue.infrastructure.view;

import io.github.aldepe.taverna.catalogue.domain.EntryKind;
import io.github.aldepe.taverna.catalogue.domain.Equipment;
import io.github.aldepe.taverna.catalogue.domain.HeroSheet;
import io.github.aldepe.taverna.catalogue.domain.MagicItem;
import io.github.aldepe.taverna.catalogue.domain.Monster;
import io.github.aldepe.taverna.catalogue.domain.Rule;
import io.github.aldepe.taverna.catalogue.domain.Sheet;
import io.github.aldepe.taverna.catalogue.domain.Spell;
import io.github.aldepe.taverna.rulebook.Background;
import io.github.aldepe.taverna.rulebook.Feat;
import io.github.aldepe.taverna.rulebook.HeroClass;
import io.github.aldepe.taverna.rulebook.HeroOption;
import io.github.aldepe.taverna.rulebook.Species;
import io.github.aldepe.taverna.rulebook.Subclass;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** Turns a sheet into JSON and back, for the database and for the files of the document. */
@Component
public class SheetJson {

    private final JsonMapper mapper;

    SheetJson(JsonMapper mapper) {
        this.mapper = mapper;
    }

    public String write(Sheet sheet) {
        return mapper.writeValueAsString(
                switch (sheet) {
                    case Monster monster -> MonsterView.of(monster);
                    case Spell spell -> SpellView.of(spell);
                    case Equipment thing -> EquipmentView.of(thing);
                    case MagicItem item -> MagicItemView.of(item);
                    case Rule rule -> RuleView.of(rule);
                    case HeroSheet(var option) -> viewOf(option);
                });
    }

    private static Object viewOf(HeroOption option) {
        return switch (option) {
            case HeroClass it -> HeroClassView.of(it);
            case Subclass it -> SubclassView.of(it);
            case Species it -> SpeciesView.of(it);
            case Background it -> BackgroundView.of(it);
            case Feat it -> FeatView.of(it);
        };
    }

    public Sheet read(EntryKind kind, String json) {
        return read(kind, mapper.readTree(json));
    }

    public Sheet read(EntryKind kind, JsonNode json) {
        return switch (kind) {
            case MONSTER -> mapper.treeToValue(json, MonsterView.class).toMonster();
            case SPELL -> mapper.treeToValue(json, SpellView.class).toSpell();
            case EQUIPMENT -> mapper.treeToValue(json, EquipmentView.class).toEquipment();
            case MAGIC_ITEM -> mapper.treeToValue(json, MagicItemView.class).toMagicItem();
            case RULE -> mapper.treeToValue(json, RuleView.class).toRule();
            case CLASS ->
                new HeroSheet(mapper.treeToValue(json, HeroClassView.class).toClass());
            case SUBCLASS ->
                new HeroSheet(mapper.treeToValue(json, SubclassView.class).toSubclass());
            case SPECIES ->
                new HeroSheet(mapper.treeToValue(json, SpeciesView.class).toSpecies());
            case BACKGROUND ->
                new HeroSheet(mapper.treeToValue(json, BackgroundView.class).toBackground());
            case FEAT -> new HeroSheet(mapper.treeToValue(json, FeatView.class).toFeat());
        };
    }
}
