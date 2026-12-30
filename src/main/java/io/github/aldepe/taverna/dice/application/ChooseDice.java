package io.github.aldepe.taverna.dice.application;

import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.Enamel;
import io.github.aldepe.taverna.shared.UseCase;

/** Each person has their own dice, and the others see them roll with their colours. */
@UseCase
public class ChooseDice {

    private final Wardrobe wardrobe;
    private final DiceSetRepositoryPort sets;

    ChooseDice(Wardrobe wardrobe, DiceSetRepositoryPort sets) {
        this.wardrobe = wardrobe;
        this.sets = sets;
    }

    public Enamel read(AccountId who) {
        return wardrobe.enamelOf(who);
    }

    public void execute(AccountId who, Enamel enamel) {
        sets.save(who, enamel);
    }
}
