package io.github.aldepe.taverna.tabletop.infrastructure.persistence;

import io.github.aldepe.taverna.shared.Power;
import io.github.aldepe.taverna.shared.Power.Comeback;
import io.github.aldepe.taverna.shared.Power.PowerKind;
import io.github.aldepe.taverna.tabletop.domain.Spent;
import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import java.util.Optional;

@Embeddable
record PowerRow(
        @Enumerated(EnumType.STRING) @Column(nullable = false)
        PowerKind kind,

        @Column(nullable = false) String name,

        @Enumerated(EnumType.STRING) @Column(nullable = false)
        Comeback comeback,

        @Column(nullable = false) int times,

        @Column(name = "recharges_from") Integer from,

        @Column(nullable = false) int used,

        Integer rolled) {

    static PowerRow of(Spent spent) {
        var power = spent.power();
        return new PowerRow(
                power.kind(),
                power.name(),
                power.comeback(),
                power.times(),
                power.from().orElse(null),
                spent.used(),
                spent.rolled().orElse(null));
    }

    Spent toSpent() {
        return new Spent(
                new Power(kind, name, comeback, times, Optional.ofNullable(from)), used, Optional.ofNullable(rolled));
    }
}
