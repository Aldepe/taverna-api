package io.github.aldepe.taverna.catalogue.infrastructure.view;

import io.github.aldepe.taverna.catalogue.domain.EntryKind;
import io.github.aldepe.taverna.catalogue.domain.Equipment;
import io.github.aldepe.taverna.catalogue.domain.MagicItem;
import io.github.aldepe.taverna.catalogue.domain.Monster;
import io.github.aldepe.taverna.catalogue.domain.Rule;
import io.github.aldepe.taverna.catalogue.domain.Sheet;
import io.github.aldepe.taverna.catalogue.domain.Spell;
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
                });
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
        };
    }
}
