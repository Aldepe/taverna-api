package io.github.aldepe.taverna.tabletop.infrastructure;

import io.github.aldepe.taverna.tabletop.application.DicePort;
import java.security.SecureRandom;
import org.springframework.stereotype.Component;

/** Nobody can guess what comes next, so nobody can say that they are loaded. */
@Component
class SecureDice implements DicePort {

    private final SecureRandom random = new SecureRandom();

    @Override
    public int d20() {
        return roll(20);
    }

    @Override
    public int d6() {
        return roll(6);
    }

    private int roll(int sides) {
        return random.nextInt(sides) + 1;
    }
}
