# 0010. A creature is the same on every map

- Status: accepted
- Date: 2026-12-29

## Context

Until now a token had everything: its name, its image, who moves it and where it is. With health, that falls short. Sir Aldric leaves the forest wounded, the DM opens the map of the cave, and there his token would be unhurt.

## Options

| | For | Against |
|---|---|---|
| **A creature of the campaign, and a token on each map that stands for it** | Its health goes with it. The character sheets and the catalogue of monsters of the next phases fit there | The tokens of 0.3.0 have to be split in two |
| Each token with its own health | Nothing to change | At each change of map, somebody writes down again the health of everybody |

## Decision

- A **creature** is what does not depend on the map: name, image, size, who plays with it, health, armour class, bonus to the initiative, speed, states, and the notes of the DM. A **token** is where it is on one map, where it looks, and whether it is hidden.
- On one map there is at most one token of each creature. Eight goblins are eight creatures, and each one bleeds on its own.
- A creature without an owner disappears with its last token. One with an owner is a character, and it waits for the next map.
- The DM can change everything. Whoever plays with a character can change its numbers, its health and its states, and nothing else.
- **What each one sees of the health is decided by the server.** There are four ways: numbers, a bar, a word or nothing. The table has one for the enemies and another for the companions, both a word to begin with, and a creature can have its own. The DM always sees numbers, and each player the ones of their character. The bar goes in steps of 5 %, so that nobody can count.
- Somebody who has fallen is seen by everybody who sees the token. Hiding that would only cause confusion.

## Why

The rule about who sees what already lived next to the token (0008), in a plain function. The health follows the same way: before a message exists, it has already been turned into what that person can know. The web of a player never gets a number that it should not show.

## What it costs

- Reading a map is now two tables more.
- The tokens that existed get a creature each, also when they were the same character on two maps. They can be joined by taking one away and putting the other one from the bag.
