package io.github.aldepe.taverna.catalogue.domain;

import static java.util.stream.Collectors.toMap;

import io.github.aldepe.taverna.catalogue.domain.Monster.LegendaryUses;
import io.github.aldepe.taverna.catalogue.domain.Monster.Numbers;
import io.github.aldepe.taverna.catalogue.domain.Monster.Section;
import io.github.aldepe.taverna.catalogue.domain.Monster.Worth;
import io.github.aldepe.taverna.rulebook.Ability;
import io.github.aldepe.taverna.shared.Emblem;
import io.github.aldepe.taverna.shared.Enamel;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Stream;

/** Monsters for the tests, where only one thing matters each time. */
public final class Monsters {

    private Monsters() {}

    public static Monster with(Map<Section, List<Feature>> features) {
        return monster(features, Optional.empty());
    }

    static Monster legendary(LegendaryUses uses) {
        return monster(Map.of(), Optional.of(uses));
    }

    private static Monster monster(Map<Section, List<Feature>> features, Optional<LegendaryUses> legendary) {
        return new Monster(
                MonsterType.HUMANOID,
                List.of(MonsterSize.MEDIUM),
                Optional.empty(),
                "",
                "neutral",
                new Emblem("goblin-head", Enamel.BLUE),
                new Numbers(12, 2, 11, "2d8 + 2", "9 m", 2),
                Stream.of(Ability.values()).collect(toMap(ability -> ability, ability -> Score.AVERAGE)),
                Map.of(),
                new Worth(new Challenge("1/4"), 50, Optional.empty()),
                features,
                legendary);
    }
}
