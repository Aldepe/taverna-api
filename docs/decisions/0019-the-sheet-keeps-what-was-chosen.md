# 0019. The sheet keeps what was chosen, and the server works out the rest

- Status: accepted
- Date: 2026-12-30

## Context

The armour class of a paladin comes from the mail, the shield and a fighting style that they chose at level 2. If they put the shield away, five numbers change. Somebody has to do all those sums, every time, and get them right.

## Options

| | For | Against |
|---|---|---|
| **Save what the player has chosen, and work out the numbers when somebody asks** | Nothing can be out of date. The sheet says where each number comes from | All the rules have to be written in code |
| Save the numbers, and let each player write them | Very little to build | Nobody remembers to change the five numbers |
| Work them out in the browser | The server does not need the rules | The DM, the dice and the combat need those numbers in the server too |

## Decision

- A **hero** has two documents: what they have chosen (class of each level, species, background, scores, what they have picked, their things) and what they have spent since the last rest. There is no number in either of them that comes from another one.
- `Reckoner` turns them into the whole sheet. It is plain Java and it has no idea of the database. A whole request with a character of level 20 takes less than 20 ms. Every number has its parts: 16 of the mail, 2 of the shield, 1 of the style.
- **Any number can be corrected by hand.** The correction is one more part, with its reason, so it goes on working when the rest changes.
- The server does not stop anybody from choosing something else, such as a feat from another list, because a DM may have said yes. What runs out does run out, and whoever plays with the character can give it back.
- The action, the bonus action and the reaction are spent like everything else. The table says when somebody's turn begins, and then they come back.
- While somebody creates a character, the browser sends what is chosen so far and gets the numbers, and nothing is saved.
- **A hero is the same creature that is on the map** (0010). They have the same id. When the sheet changes, its health, its armour class and its speed go to the token, and a blow on the map is in the sheet. The table does not know what a sheet is: it only asks whoever wants to know when a creature changes.
- Of a hero, a player gets the name, the class and the level. The whole sheet is only for whoever plays with it and for the DM.

## Why

The person who plays wants to choose, and not to add. And when a number looks wrong, the answer is not "trust me" but the list of where it comes from.

## What it costs

- If a class changes in the catalogue, the sheets change with it. That is nearly always good, and for the other times there are the corrections.
- Every request about a group works out all of its sheets again. With six characters of level 20 it is around 70 ms.
