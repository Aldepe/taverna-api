# 0011. The combat is part of the table

- Status: accepted
- Date: 2026-12-29

## Context

A combat is a list of who fights, in which order, and whose turn it is. It lives on a map, with its tokens, and everybody has to see it change at the same time. What the DM hides also fights, and the players must not find out.

## Options

| | For | Against |
|---|---|---|
| **Inside the module of the table** | It shares the turn to change things, the order of the messages and the picture that is asked for after a cut (0008). They cannot contradict each other | The module grows |
| A module of its own | Smaller pieces | Both would have to tell each other everything and agree on the order, which is where the strange failures are born |

And for the blows:

| | For | Against |
|---|---|---|
| **Each one is written down** | It never counts twice, it can be undone, and one day it can tell the story of the combat | One more table, and it grows |
| Only the health that is left | Simpler | When two people touch the same creature at once, one of them is refused and has to repeat it |

## Decision

- There is one combat for each map, so the DM can have the ambush of the next one ready.
- **Before the first round everybody writes their initiative down.** The monsters roll by themselves, once for each group of equals, as the rules say. Each player writes what their dice gave, or asks the server to roll. The DM can correct any of them, put those who tie in order, and begin without waiting for anybody.
- **Passing the turn says which one is over.** If two people press at once, or the web repeats it after a cut, the second one finds that it is already done.
- A monster that has fallen has no more turns. A character that has fallen does, because of the rolls against death.
- A state can last some rounds. It ends with the turn of whoever suffers it. When the combat ends, the ones that were counting rounds end too.
- **A blow is "eight points less", and not "eleven points left".** It has an identifier that the web chooses, so receiving it twice is the same as once. Undoing it gives back what it really took away, which is not always what was asked for.
- **The turn of somebody hidden does not exist for the players.** They go on seeing the last turn that they could see, and its round. If nothing changes for them, they get no message at all.
- The dice of the server are the ones of `SecureRandom`. Nobody can say that they are loaded.

## Why

All of it is decided next to the same row that already puts the changes of a table in order. There is nothing to synchronise, because there is only one thing.

## What it costs

- The module of the table is the biggest one by far. What is inside is separated by what it is about, and the day that something else needs the combat without a map, it will have to come out.
- The whole combat travels each time that something changes in it. With thirty people fighting it is about two kilobytes.
- If the turn goes back, a state that had just ended does not return by itself.
- Whoever ends their turn and sees that nobody comes next can guess that somebody hidden is playing. Their screen says that they have finished, and not that anybody else has begun.
