# 0021. The server throws the dice, and the DM decides about the damage

- Status: accepted
- Date: 2026-12-30

## Context

At a table, a die is something that everybody sees fall. Here each person is in front of their own screen, and the number has to be the same for all of them, and nobody should be able to choose it.

## Options

| | For | Against |
|---|---|---|
| **The server throws them and tells everybody** | Nobody can cheat, and everybody sees the same | The browser has to pretend that they roll |
| The browser of whoever rolls | The dice really decide | Anybody could send a 20 |

And after hitting somebody:

| | For | Against |
|---|---|---|
| **The damage is a proposal, and the DM says all, half or nothing** | Resistances, shields and "the goblin steps aside" have a place | One click more |
| It is taken away at once | Faster | The DM would spend the evening undoing |

## Decision

- There is a module for the dice, `dice`. It understands formulas such as `2d20kh1+5`, throws them with a secure generator, keeps them, and knows who can see each roll.
- A roll can be for **everybody**, only for the **DM**, or **blind**: the player rolls, everybody sees that they have, and only the DM knows what came out. The number does not travel to anybody else.
- With a sheet, the web only says what it wants to roll, "Stealth" or "the longsword", and the server puts the number. For a monster, the numbers are inside of a text, so it is the DM who sends them.
- **An attack against somebody says if it hits**, and never the armour class. The damage waits for the DM. It is one more blow of the combat (0011), so it can be undone.
- Whoever has dice on their own table can say what they show. It is written that they were real ones.
- The DM can ask for a roll, to whoever they want and with a difficulty that only they know. The monsters and the characters without a player roll at once.
- What the die of twenty has done to each one in a session is counted from the rolls that everybody saw.

## Why

The dice are the only thing in the game that nobody can argue with. That is worth a round trip to the server.

## What it costs

- A table that rolls a lot keeps some thousands of rolls. They are small, and a campaign keeps them all.
