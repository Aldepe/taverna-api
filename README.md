# taverna-api

Backend of Taverna, a campaign manager and virtual tabletop for D&D 5e that runs on your own PC. It keeps the data, decides who can see and do what, and gives the web to the browser. The web has its own repository, `taverna-web`.

**Where it is now:** the foundations. It starts, stops, updates and keeps its data. There are no accounts or campaigns yet.

## Play with it

You need Windows with [Docker Desktop](https://www.docker.com), [Java 21](https://adoptium.net) and [Node.js 24](https://nodejs.org), and the two repositories in the same folder.

| Double click on | What it does |
|---|---|
| `start.bat` | Starts the database and the server and opens the browser. The first time it also builds everything, which takes a minute or two. |
| `stop.bat` | Closes the server and the database. The data stays. |
| `update.bat` | Builds the code you have now and installs it. Until then, changes in the code do not reach the Taverna you play with. |

Nothing important is inside the repositories, so you can move or delete them without losing a campaign:

| What | Where |
|---|---|
| Installed version, settings and logs | `C:\Users\<you>\Taverna` |
| Database | The Docker volume `taverna_data` |

### Settings

They are in `C:\Users\<you>\Taverna\config\settings.txt`. Stop Taverna and start it again after a change.

| Setting | Usual value | What it is |
|---|---|---|
| `PORT` | 8100 | Where the browser finds Taverna |
| `DB_PORT` | 5440 | The database. Only this PC can reach it |
| `LOCAL_NETWORK` | false | With `true`, other devices in your network can open Taverna |

Leave `LOCAL_NETWORK` in false when you are in a network you do not trust, such as the one of a bar or a hotel. The first time you allow it, Windows may ask whether Java can accept connections: only private networks are needed.

### When something goes wrong

The scripts say what happened and what to do. The rest is in `C:\Users\<you>\Taverna\logs`: `taverna.log` for the server and `build-server.log` or `build-web.log` for an update that failed. Problems that already have a known cause are in [docs/troubleshooting.md](docs/troubleshooting.md).

## Change it

`dev.bat` opens the server and the web in two windows, and both reload when the code changes. They have their own ports and their own database, so a broken experiment never touches your campaigns.

| What | Address |
|---|---|
| Web | http://localhost:4210 |
| Documentation of the API | http://localhost:8110/swagger-ui.html |

To debug from an editor, run `TavernaApplication` with the profile `dev`.

| Command | What it does |
|---|---|
| `./mvnw verify` | The same checks as the CI: format, tests and static analysis |
| `./mvnw test -DexcludedGroups=integration` | Only the quick tests, without Docker |
| `./mvnw spotless:apply` | Fixes the format |
| `./mvnw test -Dtest=ApiContractTest -Dcontract.update=true` | Accepts a change in the API and writes it to `docs/openapi.json` |
| `powershell scripts\smoke-test.ps1` | Builds, starts, breaks and stops a separate copy of everything, in about a minute |

### How the code is organised

Each package under `io.github.aldepe.taverna` is a module, and all of them have the same three layers:

```
status/
  domain/          what is always true. Plain Java
  application/     what can be asked for, and the ports it needs to do it
  infrastructure/  REST, the database and everything else that touches the outside
```

| Module | What it does |
|---|---|
| `status` | Says which version is running and since when |
| `platform` | What every module needs from Spring: security, errors, transactions and giving the web to the browser |
| `shared` | The few types that any module can use |

Dependencies go inwards, and a module can only use what is directly in the package of another one. `ArchitectureTest` and `ModularityTest` fail when that is not true.

Flyway creates the tables from `src/main/resources/db/migration` when the server starts. A migration that has reached `main` is never edited: the next change goes in a new file.

The reasons behind all this are in [docs/decisions](docs/decisions), and the way of working in [CONTRIBUTING.md](CONTRIBUTING.md).
