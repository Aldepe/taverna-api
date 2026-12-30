package io.github.aldepe.taverna.catalogue.infrastructure.view;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonInclude.Include;
import io.github.aldepe.taverna.catalogue.domain.Equipment;
import io.github.aldepe.taverna.catalogue.domain.Equipment.Fact;
import io.github.aldepe.taverna.catalogue.domain.EquipmentCategory;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema.RequiredMode;
import java.util.EnumMap;
import java.util.Map;
import java.util.Objects;

@JsonInclude(Include.NON_NULL)
@Schema(description = "Something that can be bought")
public record EquipmentView(
        @Schema(requiredMode = RequiredMode.REQUIRED, enumAsRef = true)
        EquipmentCategory category,

        @Schema(requiredMode = RequiredMode.REQUIRED) String cost,

        @Schema(description = "Missing when it weighs nothing")
        String weight,

        @Schema(requiredMode = RequiredMode.REQUIRED) FactsView facts,

        @Schema(requiredMode = RequiredMode.REQUIRED, description = "Empty for a weapon, an armour and a tool")
        String text) {

    @JsonInclude(Include.NON_NULL)
    @Schema(description = "The ones that it does not have are missing")
    public record FactsView(
            String damage,
            String properties,
            String mastery,
            String armorClass,
            String strength,
            String stealth,

            @Schema(description = "How long it takes to put it on")
            String donning,

            String ability,
            String use,
            String craft,
            String variants) {

        static FactsView of(Map<Fact, String> facts) {
            return new FactsView(
                    facts.get(Fact.DAMAGE),
                    facts.get(Fact.PROPERTIES),
                    facts.get(Fact.MASTERY),
                    facts.get(Fact.ARMOR_CLASS),
                    facts.get(Fact.STRENGTH),
                    facts.get(Fact.STEALTH),
                    facts.get(Fact.DONNING),
                    facts.get(Fact.ABILITY),
                    facts.get(Fact.USE),
                    facts.get(Fact.CRAFT),
                    facts.get(Fact.VARIANTS));
        }

        Map<Fact, String> toFacts() {
            var facts = new EnumMap<Fact, String>(Fact.class);
            facts.put(Fact.DAMAGE, damage);
            facts.put(Fact.PROPERTIES, properties);
            facts.put(Fact.MASTERY, mastery);
            facts.put(Fact.ARMOR_CLASS, armorClass);
            facts.put(Fact.STRENGTH, strength);
            facts.put(Fact.STEALTH, stealth);
            facts.put(Fact.DONNING, donning);
            facts.put(Fact.ABILITY, ability);
            facts.put(Fact.USE, use);
            facts.put(Fact.CRAFT, craft);
            facts.put(Fact.VARIANTS, variants);
            facts.values().removeIf(Objects::isNull);
            return facts;
        }
    }

    public static EquipmentView of(Equipment thing) {
        return new EquipmentView(
                thing.category(),
                thing.cost(),
                thing.weight().isEmpty() ? null : thing.weight(),
                FactsView.of(thing.facts()),
                thing.text());
    }

    public Equipment toEquipment() {
        return new Equipment(category, cost, Objects.requireNonNullElse(weight, ""), facts.toFacts(), text);
    }
}
