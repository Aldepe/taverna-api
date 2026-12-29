# 0009. The images are files, and the browser prepares them

- Status: accepted
- Date: 2026-12-29

## Context

A map that somebody downloads can weigh 30 MB, and each player has to receive it through the same Wi-Fi. A photo made with a phone says inside where it was taken. And a file that arrives from outside is the oldest way of getting something bad into a server.

## Options

| | For | Against |
|---|---|---|
| **The browser of the DM prepares them and the server checks them** | They arrive small, without the data of the camera, and the server does not stop to do it | They lose a little quality, which is hard to notice |
| The server converts them | Any browser will do | One more library in Java. A map of 8000 pixels needs 250 MB of memory while it is converted, and the server has 512 |
| They are kept as they are | The original quality | Every player downloads the 30 MB, and a photo can say where somebody lives |

## Decision

- The browser shrinks a map to 8192 pixels at most, and a token to 512, and saves them as WebP. Doing that also leaves out everything that was not the picture.
- The server does not trust it. It looks at the first bytes to know what the file really is, only accepts WebP, JPEG and PNG, reads the size from the file and not from the request, and has a limit for the weight and for the pixels.
- The files are in a folder outside the repositories, with an identifier that nobody can guess instead of the name they had. The database keeps the rest: whose it is, its name and its size.
- An image is given with its own type, telling the browser not to guess another one, and only to who can see it. For the DM that is every image of the campaign. For a player, the ones that are on the table at that moment.
- An image never changes, so the browser keeps it. A second session with the same map does not download it again.

## Why

Inside the database a backup would be one single thing, but every map would go through its memory, and PostgreSQL is not a good file server. A folder can be opened, copied and looked at.

## What it costs

- A backup has to include the folder and the database, and both at the same time. That is for the phase of the backups.
- Safari cannot write WebP. There the maps are JPEG, which weigh more.
- If the server closes in the exact moment between saving a file and saving its row, the file stays there without an owner. It takes up space and nothing else.
