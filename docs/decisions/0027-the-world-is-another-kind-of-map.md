# 0027. The world is another kind of map

- Status: accepted
- Date: 2026-12-31

## Context

A campaign has a table, where people fight, and a world, where they travel. Both are images with things on them, so it could be the same thing twice.

## Options

| | For | Against |
|---|---|---|
| The world is one more map of the table | The tokens, the fog and the drawings are already there | A city is not a token. It would have squares, turns and health that mean nothing, and a table can only show one map |
| **A module of its own, with the places of the story on its maps** | Each one has what it needs | The fog has to be shared, and not copied |

## Decision

- The module is `atlas`. It has maps, places on them, routes, and the banner of the group. The table does not know that it exists.
- **A place on a map is a page of the story.** The map only keeps where it is and how it is drawn. Its name, its picture and what happens there are in the page, so they are written once. The same page can have a battle map too, and that is where both kinds meet.
- A map can be the one of a place that is on another map: the world, a region, a city.
- **A player gets a place when they know its page and it is not under the fog.** A route, when they know both ends and all of its bends are uncovered. They always know where they are, but not how it is called if nobody has told them.
- **What changes is told by comparing.** The server looks at what each person saw before and at what they see after, and sends the difference. There is one place in the code where it is decided what is seen, so nobody has to think about it again for each kind of change.
- The group is only in one place of one map. When it moves, the web says by which routes, and the server checks that they follow each other. With fog, they uncover what is around their way.
- The kilometres of a map are the ones from side to side. With them the web says how long each route is and how many days it takes, with the paces of the rules: 36 kilometres in a normal day, 27 slowly and 45 quickly. By sea it is what a sailing ship does, 72.
- The cells and the pieces of the fog are the ones of 0025, in `shared` and in `images`.

## Why

Two things that look the same but change for different reasons are easier apart.

## What it costs

- With a change in a covered map, the whole net of what is known travels again. It is one or two kilobytes.
- Weather, encounters on the way and food are not there. The DM says them.
