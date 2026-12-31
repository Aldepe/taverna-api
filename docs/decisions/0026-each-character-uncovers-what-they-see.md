# 0026. Each character uncovers what they see, for all the group

- Status: accepted
- Date: 2026-12-31

## Context

Uncovering a map by hand is slow in a dungeon with many corners, and the DM has other things to do. If the map has walls, the server can know what somebody sees from where they are.

## Decision

- The DM draws the walls and the doors once, and says that the characters uncover the map as they go. By hand is still possible, at the same time, for everybody or for only one of the players.
- **What one of them sees is seen by the whole group**, and what they have seen before stays, without anybody who could be there now. It was asked, and it is how most groups play: they talk to each other.
- In a map with light one sees up to the walls. **In a dark one, as far as the sheet says**: the darkvision of the character, or the light that they carry. A candle is 3 metres, a torch 12, a lamp 13.5 and a lantern 18, which is what the rules say for each one with its dim light. The light of one of them is good for the rest.
- **A player can only take their token to where there is a way** by what they know, without going through a wall or a closed door. The answer does not say which of the reasons it was.
- The players do not get the walls. They would draw the map for them.
- It is worked out in the server, in cells, with rays from the middle of each token. A map can have 2000 walls.

## Why

The one who decides what is seen has to be the one who keeps the secret (0025). If the browser of the player worked it out, it would need the walls and the whole map.

## What it costs

- Walls have to be drawn. Without them, the characters see everything around them.
- It looks from the middle of the token, so somebody big who is half behind a corner sees less than they should.
- Sheets that were written before this do not say how far they see in the dark. The server finds it out from the species or from the monster when the map is covered.
