package io.github.aldepe.taverna.dice.infrastructure;

import io.github.aldepe.taverna.dice.QuietDice;
import java.security.SecureRandom;
import org.springframework.stereotype.Component;

/** Nobody can guess what comes next, so nobody can say that they are loaded. */
@Component
class SecureDice implements QuietDice {

    private final SecureRandom random = new SecureRandom();

    @Override
    public int roll(int sides) {
        return random.nextInt(sides) + 1;
    }
}
