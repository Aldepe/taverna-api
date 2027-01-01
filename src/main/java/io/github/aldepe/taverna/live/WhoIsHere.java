package io.github.aldepe.taverna.live;

import io.github.aldepe.taverna.shared.AccountId;
import java.util.List;
import java.util.Optional;

/** Everybody who has some campaign open now, in whichever it is. */
public interface WhoIsHere {

    /**
     * Somebody with a device. The same person can be here with several.
     *
     * @param browser what it says about itself
     * @param comfort how well it goes for them, when they have said it
     */
    record Visitor(AccountId account, String browser, Optional<Comfort> comfort) {}

    /**
     * @param frames how many pictures of the map they see in each second, or nothing when they are not looking at one
     * @param delay how long it takes to ask something and get the answer, in milliseconds
     */
    record Comfort(Optional<Integer> frames, int delay) {}

    List<Visitor> everywhere();
}
