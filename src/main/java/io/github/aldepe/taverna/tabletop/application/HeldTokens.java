package io.github.aldepe.taverna.tabletop.application;

import io.github.aldepe.taverna.shared.Helper;
import io.github.aldepe.taverna.tabletop.application.HandsPort.Held;
import io.github.aldepe.taverna.tabletop.domain.GameTable;
import io.github.aldepe.taverna.tabletop.domain.OpenMap;
import io.github.aldepe.taverna.tabletop.domain.TableEvent.TokenLetGo;
import io.github.aldepe.taverna.tabletop.domain.Token;

/**
 * Carrying a token does not look in the database, so what is in a hand is remembered as it was when it was taken.
 * Whoever changes something about it has to say it here. Otherwise, the players would go on seeing by where somebody
 * carries a token that has just been hidden from them.
 */
@Helper
final class HeldTokens {

    private final HandsPort hands;
    private final TableEventsPort events;

    HeldTokens(HandsPort hands, TableEventsPort events) {
        this.hands = hands;
        this.events = events;
    }

    void changed(OpenMap map, Token token) {
        hands.holding(token.id()).ifPresent(held -> update(held, map, token));
    }

    /** The players cannot go on with what they had on a map that is not on the table any more. */
    void changed(GameTable table) {
        for (var held : hands.in(table.campaign())) {
            var map = held.map();
            update(held, new OpenMap(map.map(), table.shows(map.id()), map.fog()), held.token());
        }
    }

    /** Something else covers this map now, so perhaps some people do not see them go by any more. */
    void changed(OpenMap map) {
        for (var held : hands.in(map.campaign())) {
            if (held.map().id().equals(map.id())) {
                update(held, map, map.place(held.token(), held.token().at()));
            }
        }
    }

    private void update(Held held, OpenMap map, Token token) {
        if (map.visibleTo(held.holder()) && token.obeys(held.holder())) {
            hands.update(new Held(map, token, held.hand(), held.holder()));
        } else {
            hands.letGo(token.id());
            // To the ones who were seeing it.
            events.publish(new TokenLetGo(held.map(), held.token()));
        }
    }
}
