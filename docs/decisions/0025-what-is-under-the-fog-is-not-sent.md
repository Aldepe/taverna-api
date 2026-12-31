# 0025. What is under the fog is not sent

- Status: accepted
- Date: 2026-12-31

## Context

The DM covers a map and uncovers it as the players go. A map is an image that the browser downloads whole. If the fog was only painted over it, anybody who knows where the browser keeps its files would have the whole dungeon.

## Options for the image

| | For | Against |
|---|---|---|
| Paint the fog in the browser | Nothing to build | It hides nothing from whoever looks for it |
| The server paints a new image each time that something is uncovered | Only one file for each map | A map of 8192 by 8192 pixels takes seconds, and that happens in every step of a character |
| **The image is cut in pieces, and each piece only has what that person has seen** | A step only changes one or two pieces, and the browser keeps the rest | The image has to be cut once |

And for who cuts it: the server would need a library that reads WebP, and as much memory as the whole image takes when it is open. The browser of the DM already has it open.

## Decision

- **The browser of the DM cuts the image** the first time that a map is covered, in squares of 512 pixels. They are JPEG, because Java can write it without any library.
- **The server covers them.** When a player asks for a piece, it paints over whatever they have not seen. A piece where they have not seen anything does not exist for them, and neither does the whole image.
- What somebody has seen is a net of cells over the image, 512 at most from side to side. It travels as how many cells are out, how many are in, how many are out again, and most of the times that is less than a kilobyte.
- The address of a piece has a sum of what is seen of it. While that is the same the browser does not ask again.
- **A token, a drawing or a turn that is under the fog is not sent either.** When it is uncovered the server says that it has appeared, and when it is covered again, that it has gone. The characters of the players are always seen, because everybody knows where their friends are.
- The DM has the whole image and sees through the fog.

## Why

A secret that is in the browser of a player is not a secret.

## What it costs

- Covering a map for the first time takes some seconds, while the image is cut and sent.
- The pieces take up as much of the disk as the map.
- A player who has uncovered all of it downloads a bit more than with the image in one file.
