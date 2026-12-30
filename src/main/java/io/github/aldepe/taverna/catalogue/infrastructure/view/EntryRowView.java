package io.github.aldepe.taverna.catalogue.infrastructure.view;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonInclude.Include;
import io.github.aldepe.taverna.catalogue.domain.CharacterClass;
import io.github.aldepe.taverna.catalogue.domain.Entry;
import io.github.aldepe.taverna.catalogue.domain.EntryKind;
import io.github.aldepe.taverna.catalogue.domain.Equipment;
import io.github.aldepe.taverna.catalogue.domain.EquipmentCategory;
import io.github.aldepe.taverna.catalogue.domain.MagicItem;
import io.github.aldepe.taverna.catalogue.domain.MagicItemCategory;
import io.github.aldepe.taverna.catalogue.domain.Monster;
import io.github.aldepe.taverna.catalogue.domain.MonsterSize;
import io.github.aldepe.taverna.catalogue.domain.MonsterType;
import io.github.aldepe.taverna.catalogue.domain.Origin.EntryLanguage;
import io.github.aldepe.taverna.catalogue.domain.Origin.Own;
import io.github.aldepe.taverna.catalogue.domain.Origin.Published;
import io.github.aldepe.taverna.catalogue.domain.Rarity;
import io.github.aldepe.taverna.catalogue.domain.Rule;
import io.github.aldepe.taverna.catalogue.domain.RuleFamily;
import io.github.aldepe.taverna.catalogue.domain.Spell;
import io.github.aldepe.taverna.catalogue.domain.SpellSchool;
import io.github.aldepe.taverna.platform.EmblemView;
import io.github.aldepe.taverna.shared.ImageId;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema.RequiredMode;
import java.util.List;
import java.util.UUID;

@JsonInclude(Include.NON_NULL)
@Schema(description = "Something of the catalogue in a list, with only what is needed to choose it")
public record EntryRowView(
        @Schema(requiredMode = RequiredMode.REQUIRED) UUID id,

        @Schema(requiredMode = RequiredMode.REQUIRED, enumAsRef = true)
        EntryKind kind,

        @Schema(requiredMode = RequiredMode.REQUIRED) String name,
        @Schema(requiredMode = RequiredMode.REQUIRED) String english,

        @Schema(requiredMode = RequiredMode.REQUIRED, description = "Whoever asks has written it")
        boolean own,

        @Schema(requiredMode = RequiredMode.REQUIRED, description = "Nobody has published it in Spanish yet")
        boolean inEnglish,

        MonsterRow monster,
        SpellRow spell,
        EquipmentRow equipment,
        MagicItemRow magicItem,
        RuleRow rule) {

    @JsonInclude(Include.NON_NULL)
    public record MonsterRow(
            @Schema(requiredMode = RequiredMode.REQUIRED) EmblemView emblem,

            @Schema(description = "Its own image, instead of the drawing")
            UUID face,

            @Schema(requiredMode = RequiredMode.REQUIRED, enumAsRef = true)
            MonsterType type,

            @Schema(requiredMode = RequiredMode.REQUIRED) List<MonsterSize> sizes,
            @Schema(requiredMode = RequiredMode.REQUIRED) String challenge,
            @Schema(requiredMode = RequiredMode.REQUIRED) int experience,
            @Schema(requiredMode = RequiredMode.REQUIRED) int armorClass,
            @Schema(requiredMode = RequiredMode.REQUIRED) int hitPoints) {}

    public record SpellRow(
            @Schema(requiredMode = RequiredMode.REQUIRED) int level,

            @Schema(requiredMode = RequiredMode.REQUIRED, enumAsRef = true)
            SpellSchool school,

            @Schema(requiredMode = RequiredMode.REQUIRED) List<CharacterClass> classes,
            @Schema(requiredMode = RequiredMode.REQUIRED) boolean ritual,
            @Schema(requiredMode = RequiredMode.REQUIRED) boolean concentration) {}

    public record EquipmentRow(
            @Schema(requiredMode = RequiredMode.REQUIRED, enumAsRef = true)
            EquipmentCategory category,

            @Schema(requiredMode = RequiredMode.REQUIRED) String cost) {}

    public record MagicItemRow(
            @Schema(requiredMode = RequiredMode.REQUIRED, enumAsRef = true)
            MagicItemCategory category,

            @Schema(requiredMode = RequiredMode.REQUIRED, enumAsRef = true)
            Rarity rarity,

            @Schema(requiredMode = RequiredMode.REQUIRED) boolean attunement) {}

    @JsonInclude(Include.NON_NULL)
    public record RuleRow(
            @Schema(requiredMode = RequiredMode.REQUIRED, enumAsRef = true)
            RuleFamily family,

            String group) {}

    public static EntryRowView of(Entry entry) {
        var sheet = entry.sheet();
        return new EntryRowView(
                entry.id().value(),
                entry.kind(),
                entry.name(),
                entry.english(),
                entry.origin() instanceof Own,
                entry.origin() instanceof Published it && it.language() == EntryLanguage.ENGLISH,
                sheet instanceof Monster monster ? of(monster, entry) : null,
                sheet instanceof Spell spell
                        ? new SpellRow(
                                spell.level(), spell.school(), spell.classes(), spell.ritual(), spell.concentration())
                        : null,
                sheet instanceof Equipment thing ? new EquipmentRow(thing.category(), thing.cost()) : null,
                sheet instanceof MagicItem item
                        ? new MagicItemRow(
                                item.category(),
                                item.rarity(),
                                !item.attunement().isEmpty())
                        : null,
                sheet instanceof Rule rule
                        ? new RuleRow(rule.family(), rule.group().isEmpty() ? null : rule.group())
                        : null);
    }

    private static MonsterRow of(Monster monster, Entry entry) {
        return new MonsterRow(
                EmblemView.of(monster.emblem()),
                entry.origin() instanceof Own own
                        ? own.face().map(ImageId::value).orElse(null)
                        : null,
                monster.type(),
                monster.sizes(),
                monster.worth().challenge().text(),
                monster.worth().experience(),
                monster.numbers().armorClass(),
                monster.numbers().hitPoints());
    }
}
