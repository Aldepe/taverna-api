package io.github.aldepe.taverna.tabletop.infrastructure;

import io.github.aldepe.taverna.tabletop.application.DicePort;
import java.security.SecureRandom;
import org.springframework.stereotype.Component;

/** Nobody can guess what comes next, so nobody can say that they are loaded. */
@Component
class SecureDice implements DicePort {

    private static final int SIDES = 20;

    private final SecureRandom random = new SecureRandom();

    @Override
    public int d20() {
        return random.nextInt(SIDES) + 1;
    }
}
