# How Taverna is made

One page to find your way. The reasons are in the [decisions](decisions), and each one is linked where it matters.

## What runs

```mermaid
flowchart LR
  subgraph Houses["The houses of the players"]
    B1[Browser]
  end
  subgraph PC["The PC of whoever has Taverna"]
    B0[Browser]
    T["Tailscale<br>(only with INTERNET=true)"]
    S["The server<br>Java 21, Spring Boot"]
    D[("PostgreSQL 18<br>in Docker")]
    F[/"images, copies, logs"/]
    W["The scripts and<br>the task of Windows"]
  end
  O[/"Another folder:<br>OneDrive, a disk"/]
  P["dnd5eapi.co, open5e.com<br>(once a week, optional)"]
  M["A mail server<br>(optional)"]
  B1 -- HTTPS, WSS --> T --> S
  B0 -- HTTP, WS --> S
  S --> D
  S --> F
  W -- start, stop, watch, copy --> S
  W -- pg_dump --> D
  W --> O
  S -.-> P
  S -.-> M
```

There is only one process, and the web is inside of it ([0003](decisions/0003-one-process-and-docker-for-the-database.md)). Docker is only for the database.

## What happens when somebody asks for something

```mermaid
sequenceDiagram
  participant Web
  participant Security as Security, limits
  participant Rest as Controller, or live command
  participant Case as Use case
  participant Domain
  participant Data as PostgreSQL, files
  participant Others as Everybody else in the campaign
  Web->>Security: cookie, CSRF, body
  Security->>Rest: who it is
  Rest->>Case: what they want
  Note over Case,Data: one transaction
  Case->>Data: who they are in this campaign
  Case->>Domain: can they, and what happens
  Case->>Data: save
  Case-->>Others: only what each one can know
  Rest-->>Web: only what they can know
```

- The domain decides and knows nothing else. The use cases ask for what they need through ports, and the infrastructure is who knows Spring, PostgreSQL and the browser ([0002](decisions/0002-modules-with-hexagonal-layers.md)).
- **What somebody cannot see is taken out before it leaves**, in the domain, and not in the web ([0014](decisions/0014-the-players-get-what-has-been-shown.md), [0025](decisions/0025-what-is-under-the-fog-is-not-sent.md)).
- What is new is told after the transaction ends well, and to each person on their own ([0008](decisions/0008-the-table-is-live.md)).

## The modules

The README has [the list](../README.md#how-the-code-is-organised). This is who knows whom. Anybody can use `shared`, `rulebook` and `platform`, so they are not here, and neither are the lines that can be followed through another module:

```mermaid
flowchart BT
  campaigns --> identity
  images --> campaigns
  live --> campaigns
  logbook --> campaigns
  archive --> images & live
  status --> live
  failures --> status
  copies --> archive & status
  catalogue --> archive
  dice --> archive
  tabletop --> dice
  heroes --> catalogue & tabletop
  story --> catalogue & tabletop
  atlas --> story
  encounters --> story
```

When a module below needs something from one above, it says so with an interface, and the one above answers. `ModularityTest` does not let them go round in circles.

## The live connection

`/api/v1/live` is a WebSocket with STOMP. The session cookie opens it, and the first message brings the same second secret as the forms.

| Address | What it is for |
|---|---|
| `/app/campaigns/{campaign}/enter` | Opening a campaign in this device. Until then nothing arrives |
| `/app/campaigns/{campaign}/maps/{map}` | What is done on a map: tokens, drawings, fog, walls |
| `/app/campaigns/{campaign}/maps/{map}/combat` | What is done in a combat |
| `/app/comfort` | How it is going in this device: its frames and how long the answers take |
| `/user/queue/answers` | Whether each command could be done, and if not, why |
| `/user/queue/news` | Everything that others do and this person can know |

Each command has an identifier, so sending it again after a cut is safe. The types of all of them are in [openapi.json](openapi.json), and the web takes them from there.

## The tables

| Module | Tables |
|---|---|
| identity | `account`, `email_link`, and the sessions: `spring_session`, `spring_session_attributes` |
| campaigns | `campaign`, `campaign_member`, `campaign_invitation` |
| images | `image` |
| story | `page`, `page_reader`, `piece`, `piece_reader`, `stage`, `session_guest`, `note`, `tie`, `tie_reader` |
| tabletop | `battle_map`, `game_table`, `creature`, `creature_state`, `creature_power`, `token`, `drawing`, `wall`, `fog`, `fog_aside`, `combat`, `fighter`, `combat_turn`, `blow` |
| heroes | `hero`, `party`, `companion`, `roll_request` |
| dice | `roll`, `dice_set` |
| encounters | `encounter`, `enemy`, `enemy_spot` |
| atlas | `world_map`, `world_pin`, `world_route`, `atlas` |
| catalogue | `entry`, `catalogue_source`, `account_book` |
| archive | `trash`, `archive_seal` |
| status, failures, copies, logbook | `server_start`, `pulse`, `failure`, `logbook`, and the view `content_mark` |

- Flyway makes them when the server starts, from `src/main/resources/db/migration`. What has reached `main` is never edited.
- The sheets, the rules and the dice of a roll are documents (`jsonb`) in their row, with what is searched for in columns of its own ([0017](decisions/0017-a-sheet-is-a-document-with-columns.md)).
- A new table of a campaign needs a foreign key that leads to it and says what happens when it goes. With that, it is already in the trash, in the files and in the copies ([0033](decisions/0033-the-tables-say-what-goes-together.md)). `ArchiveTablesTest` asks for an example.

## What the server reads from its environment

`scripts/start.ps1` gives it all of these from the settings, so they only matter to whoever opens it in another way.

| Variable | What it is |
|---|---|
| `SPRING_PROFILES_ACTIVE` | `prod` to play, `dev` to change it |
| `TAVERNA_PORT`, `TAVERNA_ADDRESS` | Where it listens. By default 8100, and only to this PC |
| `TAVERNA_DB_PORT`, `TAVERNA_DB_PASSWORD` | The database |
| `TAVERNA_PUBLIC_URL` | Where the links lead |
| `TAVERNA_WEB_ROOT`, `TAVERNA_IMAGES_DIR`, `TAVERNA_LOG_DIR`, `TAVERNA_CAMPAIGN_FILES_DIR` | The web, the images, the logs, and where a campaign waits while it comes or goes in a file |
| `TAVERNA_INTERNET` | Whether people come in from outside, and then it looks from there too |
| `TAVERNA_COPY_SCRIPT`, `TAVERNA_COPIES_DIR`, `TAVERNA_COPIES_AWAY` | Who makes the copies and where they are. Without the first one there are none |
| `TAVERNA_CONTROL_SECRET`, `TAVERNA_NOTICE_SCRIPT` | What the scripts have to say to be believed, and how to show a notification |
| `TAVERNA_MAIL_HOST`, `_PORT`, `_USER`, `_PASSWORD`, `_FROM`, `_ENCRYPTED` | The mail, if there is any |
| `TAVERNA_PUBLIC_API`, `TAVERNA_OPEN_BOOKS` | Where to look for more monsters. Empty, to never ask |

And the scripts read `TAVERNA_HOME`, `TAVERNA_INSTANCE` and `TAVERNA_WEB_REPO`, to have more than one Taverna in the same PC. The smoke test does it like that.

## The checks

| Which | What it looks at |
|---|---|
| Quick tests | The rules, without Spring nor Docker |
| Integration tests | The whole server with a real PostgreSQL and a real mail server, in Testcontainers |
| `ArchitectureTest`, `ModularityTest` | Who can know whom |
| `ApiContractTest` | That `openapi.json` says what the code does |
| Spotless, SpotBugs with find-sec-bugs, CodeQL, OSV | The format, usual mistakes, holes, and libraries with known ones |
| `scripts/smoke-test.ps1` | Installing, playing, falling, copying and going back, as whoever has it would do |
| [k6](performance.md) | That it is still fast with eight people |
