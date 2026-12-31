# taverna-api

Backend of Taverna, a campaign manager and virtual tabletop for D&D 5e that runs on your own PC. It keeps the data, decides who can see and do what, and gives the web to the browser. The web has its own repository, `taverna-web`.

**Where it is now:** accounts, campaigns, the story, the table, the combat, the monsters with their encounters, the character sheets, the dice, the maps of the world, and the copies of all of it. Everybody has an account, and a DM creates campaigns and invites the players with a link.The DM prepares the story in pages: chapters, scenes, people, places, quests, letters and secrets. Each thing is shown when its moment comes, to everybody or to only one of them, and it stays in the diary of whoever has seen it. All of them play on the same map, where they move their tokens, draw and point at things, and the others see it at once. A combat keeps the order, the turns, the health and the states of everybody, and tells each person only what they can know. What the DM hides never leaves the server. The rules come with it, in Spanish: 331 monsters, 339 spells, 415 things, the 12 classes and everything else that the free document has. The DM prepares an encounter with them, and at the table each enemy already has its numbers. The players create their characters step by step, and the server works out their sheets and throws the dice for everybody. A map can be covered with fog, and then the players only get the parts of it that their characters have seen, up to the walls and as far as their light reaches. The places of the story are also on the maps of the world, where the group travels from one to another. What everybody has to do with everybody is written once and read from both sides. And it looks after itself: it makes copies and tries them, opens again if it closes, and tells whoever has it in their PC what they have to know.

## Play with it

You need Windows with [Docker Desktop](https://www.docker.com), [Java 21](https://adoptium.net) and [Node.js 24](https://nodejs.org), and the two repositories in the same folder.

| Double click on | What it does |
|---|---|
| `start.bat` | Starts the database and the server and opens the browser. The first time it also builds everything, which takes a minute or two. |
| `stop.bat` | Closes the server and the database. The data stays. Whoever is inside is told a minute before. |
| `internet.bat` | Lets your players come in from their houses, or stops letting them. The first time it prepares everything. |
| `recover.bat` | Makes a link for somebody who has lost their password, so that you send it to them. It also chooses who looks after Taverna when nobody does. |
| `copy.bat` | Makes a copy of everything now. Taverna also makes them by itself. |
| `restore.bat` | Puts everything as it was in one of the copies. |
| `mail.bat` | Chooses an account that sends messages, or goes back to not sending any. It is optional. |
| `update.bat` | Builds the code you have now and installs it. Until then, changes in the code do not reach the Taverna you play with. |

The first person to open an account needs no invitation, and the others do. So open yours, create a campaign, and invite the rest from there.

That first account is also the **keeper**: whoever has Taverna in their PC. In the header they have a seal, which is green when all is well and red when something needs them. It opens the page «Cómo va Taverna»: how long it takes to answer, who is in and how it goes for them, the copies, what has failed, and who has come in and what has been deleted. Nobody else sees any of it.

### The copies

Taverna makes a copy of everything by itself: when a game ends, every hour in a long one, once a day if there is something new, and before updating or closing. Each one is restored somewhere else to see that it can be read. The ones of the last day stay, then one for each day, and after two weeks one for each week.

They are in the same PC, so choose another place too. Write a folder in `COPIES_AWAY`: one that goes to the cloud, such as `C:\Users\<you>\OneDrive\Taverna`, or one in another disk. They are not encrypted, so it should be a place that only you can open.

| You want to | What to do |
|---|---|
| Have a page, a map or a character back that somebody deleted | «Papelera», in the index of the campaign. It stays there for 30 days |
| Have a campaign back that was deleted | At the end of «Mis campañas», for 30 days too |
| See a campaign as it was another day, without touching anything | «Cómo va Taverna», «Ver todas», and the name of the campaign next to that day. It comes as another campaign |
| Put everything as it was | `restore.bat`. What there is now goes to another copy first |
| Go back after an update that went wrong | `restore.bat` too. If the copy is from before the update, it also goes back to that version |
| Have it all in a new PC | Install Taverna there, open it once, close it, and open `restore.bat` with the folder of the copies |

### A campaign in a file

Its DM saves it in «Jugadores», with «Guardar una copia», and brings it in «Mis campañas», here or in another Taverna. It always comes as a new campaign. The file has everything in it, with the secrets, so whoever has it can read them. It has no addresses and no passwords.

### If it closes by itself

Windows looks every minute at whether Taverna answers, and opens it again if it should be open. The players see a fire that has gone out, and when it comes back their page goes on where it was. The log of this is `logs\watch.log`. With `WATCH=false` in the settings it does not look.

### The email account, which is optional

Without it, whoever opens an invitation creates their account right there, and `recover.bat` makes a link for whoever loses the password. With it, Taverna sends those links by email, and nobody has to ask you.

`mail.bat` asks which account has to send them, tries it with a message to that same address, and saves nothing until that works.

- **Gmail** needs an [app password](https://myaccount.google.com/apppasswords), and Google only gives one to accounts with the verification in two steps.
- **The personal accounts of Outlook** do not work, because they [no longer let programs send with a password](https://support.microsoft.com/en-us/office/f4202ebf-89c6-4a8a-bec3-3d60cf7deaef).
- **Any other** works if its server uses STARTTLS, which is nearly always the port 587.

A new account only for Taverna is better than your own, because a program with that password could also read its messages. Windows encrypts it, so only your user can read it, and only in this PC.

To use another account, or none, open `mail.bat` again.

### Where things are

Nothing important is inside the repositories, so you can move or delete them without losing a campaign:

| What | Where |
|---|---|
| Installed version, settings and logs | `C:\Users\<you>\Taverna` |
| Maps and images of the tokens | `C:\Users\<you>\Taverna\images` |
| Copies | `C:\Users\<you>\Taverna\copies`, and in the folder of `COPIES_AWAY` |
| Everything else of the campaigns | The Docker volume `taverna_data` |

### Settings

They are in `C:\Users\<you>\Taverna\config\settings.txt`. Stop Taverna and start it again after a change.

| Setting | Usual value | What it is |
|---|---|---|
| `PORT` | 8100 | Where the browser finds Taverna |
| `DB_PORT` | 5440 | The database. Only this PC can reach it |
| `INTERNET` | false | With `true`, people can come in from the Internet. `internet.bat` changes it |
| `LOCAL_NETWORK` | false | With `true`, other devices in your network can open Taverna without going through the Internet |
| `PUBLIC_ADDRESS` | empty | Where the links lead. Empty means that Taverna knows it by itself. It is only needed with a domain of your own |
| `COPIES_AWAY` | empty | Where the copies go besides this PC: a folder that goes to the cloud, or another disk |
| `WATCH` | true | With `true`, Windows opens Taverna again if it closes by itself |
| `MAIL_HOST`, `MAIL_PORT`, `MAIL_USER`, `MAIL_FROM` | empty | The account that sends the messages. `mail.bat` writes them |

### Playing over the Internet

Double click on `internet.bat`. The first time it does three things:

1. It installs [Tailscale](https://tailscale.com), after asking you. It is free for people, and only your PC needs it.
2. It opens a page to sign in to Tailscale, and another one where you allow your PC to be opened from the Internet. Only you can do both.
3. It says which address you have, such as `https://taverna.your-network.ts.net`. It is always the same.

From then on, `start.bat` opens Taverna to the Internet and `stop.bat` closes it. Copy the invitation of your campaign and send it: your players only have to open the link, and they do not install anything. If you had already copied one, copy it again.

- Your PC does the work, so it has to be on. What you upload stays in it.
- Everything travels with encryption, and it is only opened in your PC. Nobody can create an account without an invitation, and the first one can only be created from your own PC or its network.
- A new address can take ten minutes to work.
- Every six months Tailscale asks you to sign in again. `start.bat` says so, and `internet.bat` takes you to the page.

If you have a domain of your own, you can use it instead. Whatever brings people in has to run in this PC, send them to `http://127.0.0.1:8100` and say who they are with `X-Forwarded-For` and `X-Forwarded-Proto`, as Caddy or a tunnel of Cloudflare do. Then write the address in `PUBLIC_ADDRESS`. [Decision 0023](docs/decisions/0023-the-players-come-in-through-a-tunnel.md) compares the ways that there are.

### Playing at home

With `LOCAL_NETWORK=true`, the devices of your network can open Taverna directly. `start.bat` says which address they have to open, and the invitations lead to it unless Taverna is also open to the Internet.

Do it only at home. Inside the network everything travels without encryption, passwords included, so somebody in the same Wi-Fi of a bar or a hotel could read it. Windows may ask whether Java can accept connections, and only the private networks are needed. If it does not ask, Java already had permission, maybe for the public ones too.

### The monsters, the classes and the rules

They come from the System Reference Document 5.2.1, the part of D&D that Wizards of the Coast lets anybody use, and they are kept in your own database. So all of it works without Internet. The six monsters and the two species that were only in the document of 2014 are there too.

The beholder, most of the subclasses and some others are not in it, because they are not free. There are two ways to have more:

- **What you have in your own books.** A DM can write their own monsters, subclasses, species, backgrounds, feats, spells and things, or paste their text, and Taverna cuts it into features with their levels. It stays in your database.
- **The books of other publishers that are open.** There are 18 of them, in English, and each DM adds the ones that they want. They come from [Open5e](https://open5e.com) the first time, and after that they are here.

Once a week, Taverna looks at whether the [public API](https://www.dnd5eapi.co) has something that is not in the document. What it finds arrives in English. It only asks for that, and says nothing about you. With the variables `TAVERNA_PUBLIC_API` and `TAVERNA_OPEN_BOOKS` it can ask other servers that work in the same way. [Decision 0016](docs/decisions/0016-the-catalogue-is-already-here-and-in-spanish.md) explains why there are two sources, and [0022](docs/decisions/0022-open-books-and-books-of-your-own.md) where the other books come from.

### When something goes wrong

When something fails in a page, it shows a code of four letters. With it, whoever has Taverna in their PC finds what happened in «Cómo va Taverna».

The scripts say what happened and what to do. The logs are in `C:\Users\<you>\Taverna\logs`: `taverna.log` for the server, which also says why a message could not be sent, and `build-server.log` or `build-web.log` for an update that failed. Problems that already have a known cause are in [docs/troubleshooting.md](docs/troubleshooting.md).

## Change it

`dev.bat` opens the server and the web in two windows, and both reload when the code changes. They have their own ports and their own database, so a broken experiment never touches your campaigns.

| What | Address |
|---|---|
| Web | http://localhost:4210 |
| Documentation of the API | http://localhost:8110/swagger-ui.html |
| The messages it sends, which never leave this PC | http://localhost:8125 |

To debug from an editor, run `TavernaApplication` with the profile `dev`.

| Command | What it does |
|---|---|
| `./mvnw verify` | The same checks as the CI: format, tests, and static analysis with a search for holes |
| `./mvnw test -DexcludedGroups=integration` | Only the quick tests, without Docker |
| `./mvnw spotless:apply` | Fixes the format |
| `./mvnw test -Dtest=ApiContractTest -Dcontract.update=true` | Accepts a change in the API and writes it to `docs/openapi.json` |
| `powershell scripts\smoke-test.ps1` | Builds, starts, plays with, breaks, restores and stops a separate copy of everything. It takes some minutes |
| `./mvnw -Pmutations test-compile pitest:mutationCoverage` | Changes the code on purpose, to see whether a test notices. It takes some minutes |
| `k6 run load/evening.js` | An evening with eight people. [docs/performance.md](docs/performance.md) says how |

What happens on the map travels through a WebSocket, at `/api/v1/live`. Its commands and messages are in the contract too. [Decision 0008](docs/decisions/0008-the-table-is-live.md) explains how it works, [0011](docs/decisions/0011-the-combat-is-part-of-the-table.md) what a combat adds, [0014](docs/decisions/0014-the-players-get-what-has-been-shown.md) what each player gets from the story, and [0021](docs/decisions/0021-the-server-throws-the-dice.md) who sees each roll.

### How the code is organised

Each package under `io.github.aldepe.taverna` is a module, and all of them have the same three layers:

```
campaigns/
  domain/          what is always true. Plain Java
  application/     what can be asked for, and the ports it needs to do it
  infrastructure/  REST, the database and everything else that touches the outside
```

| Module | What it does |
|---|---|
| `identity` | Accounts, sessions, and the links that arrive by email |
| `campaigns` | Campaigns, who is in each of them, and the invitations |
| `images` | The images that the DM uploads. It checks them, keeps them in a folder and gives them to whoever can see them |
| `tabletop` | The table: maps, grids and drawings, the creatures and their tokens, the combat, and who can see and do what with all of it |
| `story` | What the DM writes and what the players have been shown of it: the pages, the scene that is on the screen, the sessions, the notes of each one and the search |
| `atlas` | The maps of the world: the places, the routes, the group on its way, and the lands that nobody knows yet |
| `archive` | What moves whole: the trash, and the campaigns that go out or come in a file. It follows the tables, so it does not know what a map is |
| `catalogue` | The monsters, the spells, the things and the rules, where they come from, and the monsters that each DM writes |
| `encounters` | Who is waiting in each encounter, for how many characters, and how they get to the map |
| `heroes` | The character sheets: what each player has chosen, the numbers that come from it, what they have spent, the forms, the companions and the loot |
| `dice` | Throws the dice, keeps what has come out and knows who can see it |
| `rulebook` | The words that the rules are written with: abilities, changes, choices and formulas. Any module can use it |
| `live` | The connection with whoever has a campaign open: who is there, and what has to be told to each one |
| `status` | Which version is running, how it is going, and what the keeper has to know |
| `copies` | When it is time for a copy, which ones stay, and bringing back only one campaign |
| `failures` | What nobody expected, with its code |
| `logbook` | Who has come in and what has been deleted |
| `platform` | What every module needs from Spring: security, errors, transactions and giving the web to the browser |
| `shared` | The few types that any module can use |

Dependencies go inwards, and a module can only use what is directly in the package of another one. `ArchitectureTest` and `ModularityTest` fail when that is not true.

Flyway creates the tables from `src/main/resources/db/migration` when the server starts. A migration that has reached `main` is never edited: the next change goes in a new file.

[docs/architecture.md](docs/architecture.md) has the whole drawing, with the tables and the variables, and [docs/security.md](docs/security.md) says what is protected and from whom. The reasons behind it all are in [docs/decisions](docs/decisions), and the way of working in [CONTRIBUTING.md](CONTRIBUTING.md).

## The rules

The files of the catalogue are in `src/main/resources/catalogue`, and the tool that wrote them in [tools/srd](tools/srd):

> This work includes material from the System Reference Document 5.2.1 (“SRD 5.2.1”) by Wizards of the Coast LLC, available at https://www.dndbeyond.com/srd. The SRD 5.2.1 is licensed under the Creative Commons Attribution 4.0 International License, available at https://creativecommons.org/licenses/by/4.0/legalcode.

> This work includes material taken from the System Reference Document 5.1 (“SRD 5.1”) by Wizards of the Coast LLC and available at https://dnd.wizards.com/resources/systems-reference-document. The SRD 5.1 is licensed under the Creative Commons Attribution 4.0 International License available at https://creativecommons.org/licenses/by/4.0/legalcode.

The texts are divided into sheets, and some misprints are corrected. Nothing of the open books is in this repository: only which ones there are, and what they do not say about their own classes.
