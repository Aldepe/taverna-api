package io.github.aldepe.taverna.live.application;

import io.github.aldepe.taverna.live.Listener;
import io.github.aldepe.taverna.shared.AccountId;
import java.time.Instant;
import java.util.List;

/** Takes the messages to the devices. If one has just gone, there is nothing to do. */
public interface MessengerPort {

    /** Somebody of the campaign, and whether they have it open now. */
    record Person(AccountId account, String name, boolean dm, boolean here) {}

    void send(Listener to, Object message);

    void tellWhoIsHere(Listener to, List<Person> people);

    /** The campaign does not exist any more, or this person is not in it. */
    void tellThatTheyAreOut(Listener to);

    /** What is on its screen may be old, so it has to ask for everything again. It is told when what has changed is there. */
    void tellToLookAgain(Listener to);

    /** Taverna closes at that moment, and maybe it comes back at once. */
    void tellThatItCloses(Listener to, Instant at, boolean comesBack);
}
