# 0018. Each enemy takes its numbers with it

- Status: accepted
- Date: 2026-12-30

## Context

The DM prepares a fight at home: three goblins behind the barrels and their boss at the door. That evening, one click should put them on the map with their health, their armour class and their initiative.

## Options for what is in a fight

| | For | Against |
|---|---|---|
| **Each creature copies the numbers of its monster** | The table goes on by itself, as it already did. One goblin can be different from the others | The same numbers are several times in the database |
| Each creature looks at its monster | Nothing is repeated | If the DM changes the monster in the middle of a fight, everybody who is alive changes with it |

## Options for the fight itself

| | For | Against |
|---|---|---|
| **Another kind of page of the campaign** | It is in the index, a scene can point at it, and it has notes and a map as the others | The story does not know what an enemy is, so that part has to live somewhere else |
| Something apart, with its own lists | Independent | The DM would have two places to prepare one evening |

## Decision

- An **encounter** is a page that can never be shown to the players. Who is in it belongs to a module of its own, `encounters`, which knows the story, the catalogue and the table. None of them knows it.
- In an encounter there are **enemies**. Each one is a monster of the catalogue, or somebody of the campaign with the sheet of a monster. It has a name, how many there are, the numbers that the DM has changed, and where they wait on the map.
- When they go to the table, each one becomes a creature (0010) with its own copy: health, armour class, initiative, speed, size, medal and what it can only use a few times. It also remembers which monster it is, and only to be able to read the sheet.
- They arrive hidden, unless the DM says something else.
- **What can be used a few times is counted in the creature.** The legendary actions come back when its turn begins. What recharges with a die is rolled by the server at that same moment. What is once a day comes back when the DM says so.
- The players get a name, a medal and what they already knew about the health of the enemies. That it is a monster of the catalogue, which one, and what it has left is only for the DM.

## Why

A fight is something that has already begun. What happens in it must not depend on what somebody is editing in another window.

## What it costs

- If the DM corrects a monster, the ones that are already on the map stay as they were. They have to be put again.
- Two modules more, and a page whose inside is in another one.
