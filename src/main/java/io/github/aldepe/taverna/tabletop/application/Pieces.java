package io.github.aldepe.taverna.tabletop.application;

import io.github.aldepe.taverna.shared.Helper;
import io.github.aldepe.taverna.shared.RefusedException;
import io.github.aldepe.taverna.tabletop.FigureChanges;
import io.github.aldepe.taverna.tabletop.domain.Blow;
import io.github.aldepe.taverna.tabletop.domain.BlowKind;
import io.github.aldepe.taverna.tabletop.domain.Combat;
import io.github.aldepe.taverna.tabletop.domain.Creature;
import io.github.aldepe.taverna.tabletop.domain.OpenMap;
import io.github.aldepe.taverna.tabletop.domain.Point;
import io.github.aldepe.taverna.tabletop.domain.TableEvent.CharacterChanged;
import io.github.aldepe.taverna.tabletop.domain.TableEvent.CombatChanged;
import io.github.aldepe.taverna.tabletop.domain.TableEvent.TokenChanged;
import io.github.aldepe.taverna.tabletop.domain.TableEvent.TokenGone;
import io.github.aldepe.taverna.tabletop.domain.TabletopProblem;
import io.github.aldepe.taverna.tabletop.domain.Token;
import java.util.List;
import java.util.Optional;

/**
 * Saves what changes about a creature, a token or a combat and tells it wherever it can be seen. The three of them hang
 * together: a creature has a token on each map, the token can be in somebody's hand, and a combat only shows to each
 * player the ones that they can see.
 */
@Helper
final class Pieces {

    private final TokenRepositoryPort tokens;
    private final CreatureRepositoryPort creatures;
    private final CombatRepositoryPort combats;
    private final HandsPort hands;
    private final HeldTokens heldTokens;
    private final Lookout lookout;
    private final TableEventsPort events;
    private final List<FigureChanges> watchers;

    Pieces(
            TokenRepositoryPort tokens,
            CreatureRepositoryPort creatures,
            CombatRepositoryPort combats,
            HandsPort hands,
            HeldTokens heldTokens,
            Lookout lookout,
            TableEventsPort events,
            List<FigureChanges> watchers) {
        this.tokens = tokens;
        this.creatures = creatures;
        this.combats = combats;
        this.hands = hands;
        this.heldTokens = heldTokens;
        this.lookout = lookout;
        this.events = events;
        this.watchers = List.copyOf(watchers);
    }

    void save(Desk.Turn turn, Creature before, Creature after) {
        save(turn, before, after, Optional.empty());
    }

    void save(Desk.Turn turn, Creature before, Creature after, Optional<Blow> blow) {
        if (before.equals(after) && blow.isEmpty()) {
            return;
        }
        saveWithoutTheSheet(turn, before, after, blow);
        if (before.hasSheet()) {
            var by = turn.viewer().account();
            var hurt = blow.filter(it -> it.kind() == BlowKind.HURT && it.amount() > 0)
                    .isPresent();
            for (var module : watchers) {
                var update = module.changed(before.campaign(), by, Portraits.of(before), Portraits.of(after), hurt);
                saveWithoutTheSheet(turn, after, Portraits.after(update, after), Optional.empty());
            }
        }
    }

    /**
     * The numbers of a character are the ones that its sheet gave the last time. Before it matters what it sees in the
     * dark, they are asked for again, because an older version did not say that.
     */
    void readTheSheetOf(Desk.Turn turn, Creature creature) {
        if (creature.hasSheet()) {
            var by = turn.viewer().account();
            var figure = Portraits.of(creature);
            for (var module : watchers) {
                var update = module.changed(creature.campaign(), by, figure, figure, false);
                saveWithoutTheSheet(turn, creature, Portraits.after(update, creature), Optional.empty());
            }
        }
    }

    /** Its turn begins. What a character can do again is in their sheet, and what a monster can is here. */
    void begin(Creature creature) {
        if (creature.hasSheet()) {
            watchers.forEach(module -> module.begins(creature.campaign(), Portraits.of(creature)));
        }
    }

    /** For when it is the sheet itself that has changed it, and already knows. */
    void saveWithoutTheSheet(Desk.Turn turn, Creature before, Creature after, Optional<Blow> blow) {
        if (before.equals(after) && blow.isEmpty()) {
            return;
        }
        creatures.save(after);
        for (var token : tokens.of(after.id())) {
            tell(turn, token.standingFor(before), token.standingFor(after), blow);
            if (before.look().owner().isPresent() != after.look().owner().isPresent()
                    || before.sightInTheDark() != after.sightInTheDark()) {
                lookout.look(turn, turn.mapOf(token));
            }
        }
        tellCharacter(turn, Optional.of(before), Optional.of(after));
    }

    /** There can be somebody new, or somebody who has begun to belong to a player. */
    void tellCharacter(Desk.Turn turn, Optional<Creature> before, Optional<Creature> after) {
        var old = before.filter(Creature::isCharacter);
        var now = after.filter(Creature::isCharacter);
        if (old.isPresent() || now.isPresent()) {
            events.publish(new CharacterChanged(
                    now.or(() -> old).orElseThrow().campaign(),
                    turn.stamp(),
                    old,
                    now,
                    turn.table().healthRules()));
        }
    }

    /** Somebody new, who is on no map yet. */
    void add(Desk.Turn turn, Creature character) {
        if (creatures.count(character.campaign()) >= PutToken.MAX_CREATURES) {
            throw new RefusedException(TabletopProblem.TOO_MANY_THINGS);
        }
        creatures.add(character);
        tellCharacter(turn, Optional.empty(), Optional.of(character));
    }

    /** With its tokens on every map, and with its sheet. */
    void delete(Desk.Turn turn, Creature character) {
        watchers.forEach(module -> module.gone(character.campaign(), Portraits.of(character)));
        tokens.of(character.id()).forEach(token -> takeAway(turn, token));
        creatures.delete(character.id());
        tellCharacter(turn, Optional.of(character), Optional.empty());
    }

    void save(Desk.Turn turn, Token before, Token after) {
        save(turn, before, after, List.of());
    }

    /** It has got there by these places, if anybody knows it. */
    void save(Desk.Turn turn, Token before, Token after, List<Point> way) {
        var saved = tokens.save(after);
        tell(turn, before, saved, Optional.empty());
        if (saved.hasAPlayer() && !saved.at().equals(before.at())) {
            lookout.look(turn, turn.mapOf(saved), saved, way);
        }
    }

    private void tell(Desk.Turn turn, Token before, Token after, Optional<Blow> blow) {
        var map = turn.mapOf(after);
        heldTokens.changed(map, after);
        events.publish(new TokenChanged(
                map,
                turn.stamp(),
                turn.viewer().account(),
                Optional.of(before),
                after,
                turn.table().healthRules(),
                blow));
        var otherEyes = before.hidden() != after.hidden()
                || !before.witnesses().equals(after.witnesses())
                || !before.creature()
                        .look()
                        .owner()
                        .equals(after.creature().look().owner());
        if (otherEyes) {
            combats.on(map.id())
                    .ifPresent(combat ->
                            save(turn, map, Optional.of(combat.with(before)), Optional.of(combat.with(after))));
        }
    }

    void put(Desk.Turn turn, OpenMap map, Token newOne) {
        var token = map.place(newOne, newOne.at());
        tokens.add(token);
        events.publish(new TokenChanged(
                map,
                turn.stamp(),
                turn.viewer().account(),
                Optional.empty(),
                token,
                turn.table().healthRules(),
                Optional.empty()));
        if (token.hasAPlayer()) {
            readTheSheetOf(turn, token.creature());
            lookout.look(turn, map);
        }
    }

    /** It also leaves the combat. If nobody plays with the creature, it goes with its last token. */
    void takeAway(Desk.Turn turn, Token token) {
        var map = turn.mapOf(token);
        leaveTheCombat(turn, map, token);
        tokens.delete(token.id());
        hands.letGo(token.id());
        events.publish(new TokenGone(map, turn.stamp(), turn.viewer().account(), token));
        creatures.deleteAbandoned(map.campaign());
        if (token.hasAPlayer()) {
            lookout.look(turn, map);
        }
    }

    /** For a player who cannot see anybody in it, there is no combat. */
    Combat combatOn(Desk.Turn turn, OpenMap map) {
        return combats.on(map.id())
                .filter(combat -> combat.seenBy(turn.viewer()).isPresent())
                .orElseThrow(() -> new RefusedException(TabletopProblem.NO_COMBAT));
    }

    void leaveTheCombat(Desk.Turn turn, OpenMap map, Token token) {
        combats.on(map.id())
                .filter(combat -> combat.fighter(token.id()).isPresent())
                .ifPresent(combat -> {
                    save(turn, map, Optional.of(combat), Optional.of(combat.without(token.id())));
                    save(turn, token.creature(), token.creature().afterTheCombat());
                });
    }

    /** Without an after, it ends. */
    void save(Desk.Turn turn, OpenMap map, Optional<Combat> before, Optional<Combat> after) {
        if (before.equals(after)) {
            return;
        }
        after.ifPresentOrElse(combats::save, () -> combats.delete(map.id()));
        events.publish(new CombatChanged(map, turn.stamp(), before, after));
    }
}
