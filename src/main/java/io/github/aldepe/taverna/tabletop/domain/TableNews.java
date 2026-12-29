package io.github.aldepe.taverna.tabletop.domain;

import io.github.aldepe.taverna.shared.AccountId;
import java.util.Optional;

/**
 * What somebody gets to know about something that has happened on a table. It has already lost whatever is not for them,
 * so all of it can travel.
 */
public sealed interface TableNews
        permits TableEvent.TableChanged,
                TableEvent.MapChanged,
                TableNews.TokenSeen,
                TableEvent.TokenGone,
                TableEvent.TokenHeld,
                TableEvent.TokenLetGo,
                TableNews.CombatSeen,
                TableEvent.DrawingAdded,
                TableEvent.DrawingsErased,
                TableEvent.PlacePointed {

    /** A token as it is now, and the blow that has left it like that, if there was one. */
    record TokenSeen(OpenMap map, long stamp, AccountId by, SeenToken token, Optional<SeenBlow> blow)
            implements TableNews {}

    /** Without an amount for whoever does not see numbers. */
    record SeenBlow(BlowKind kind, Optional<Integer> amount) {}

    /** The whole combat as it is now, or none if it has ended. */
    record CombatSeen(OpenMap map, long stamp, Optional<SeenCombat> combat) implements TableNews {}
}
