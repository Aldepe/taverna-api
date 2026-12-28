package io.github.aldepe.taverna;

import org.junit.jupiter.api.Test;
import org.springframework.modulith.core.ApplicationModules;

/** Each package under taverna is a module. The others can only use what is directly in it, not in its subpackages. */
class ModularityTest {

    @Test
    void modulesOnlyUseWhatTheOthersOffer() {
        ApplicationModules.of(TavernaApplication.class).verify();
    }
}
