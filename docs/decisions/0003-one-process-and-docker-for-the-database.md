# 0003. One process, and Docker only for the database

- Status: accepted
- Date: 2026-12-28

## Context

Taverna has to start with one action on a Windows PC, and also be available to the tablets and laptops of the players in the same network. Paid hosting is out of the question.

## Options

| | For | Against |
|---|---|---|
| **One Java process, with PostgreSQL in Docker** | Few pieces and one address for everything | Docker Desktop has to be running |
| Everything in Docker | The closest to a real server, and easy to move to another PC | More memory, and every update builds images |
| Without Docker | The lightest one | Somebody has to look after a Windows service and its upgrades |

## Decision

- The server gives the web to the browser as well as the API. The built web is a folder, not part of the jar, so each repository is still built by itself.
- PostgreSQL 18 runs in Docker and only this PC can connect to it.
- By default the server only listens on this PC. The local network has to be allowed in the settings.
- What has to survive is in `C:\Users\<you>\Taverna` and in a Docker volume. The repositories are inside OneDrive, and a program that copies files while they are being written is not a good neighbour for a database or for maps that are being uploaded.
- Development has its own ports and its own database.
- `start` never changes the version you play with. Only `update` does, and it does not touch what is installed until the new version is complete.

## Why

With one address there is no CORS to configure, the session cookie will work without exceptions, and a player only needs one link. The version of PostgreSQL is a line in a file, the same for playing, developing and testing.

## What it costs

- Java serves the static files. A web server such as nginx does it better, but with five or six people at a table nobody will notice.
- The scripts are for Windows. On another system the pieces are the same, but they would have to be written again.
- If Taverna ever leaves this PC, the step to take is to put the server in a container too. Everything it needs already comes from outside, so no code would change.
