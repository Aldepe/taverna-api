# How fast it is, and how to know

At the table, what counts is the time from letting go of a token until everybody has seen it. Under a tenth of a second nobody notices it.

## An evening with eight people

`load/evening.js` is a DM and seven players who do not stop: they take a token, carry it, let go of it, roll dice and open pages, all at the same time for a minute and a half. A real evening is much quieter. The first half minute is counted apart, because Java gets faster while it works. It fails if 95 of each 100 changes on the map take longer than two tenths of a second, if a page takes longer than a quarter, or if anybody loses the connection.

It makes accounts, so it needs a Taverna where nobody has been, and never the one you play with. This opens one just for that:

```powershell
$env:TAVERNA_INSTANCE = 'taverna-load'
$env:TAVERNA_HOME = "$env:TEMP\taverna-load"
New-Item -ItemType Directory -Force "$env:TAVERNA_HOME\config" | Out-Null
Set-Content "$env:TAVERNA_HOME\config\settings.txt" 'PORT=8195', 'DB_PORT=5495', 'WATCH=false'
powershell scripts\start.ps1 -NoBrowser
```

[k6](https://k6.io) plays the evening. It does not have to be installed:

```powershell
docker run --rm -v "${PWD}/load:/load" -w /load grafana/k6:2.4.0 run -e TAVERNA=http://host.docker.internal:8195 /load/evening.js
```

And `powershell scripts\stop.ps1`, in the same window, closes it. To repeat it, `docker volume rm taverna-load_data` first.

With more people or for longer: `-e PEOPLE=12 -e SECONDS=300`. Up to fourteen, because nobody can open more accounts than that from the same address in a quarter of an hour.

## What it found

The changes of a campaign wait for each other, so that they have an order ([0008](decisions/0008-the-table-is-live.md)). So **what one change asks the database is what everybody else waits**. Moving a token asked thirteen things, and four of them were the same one: whether the map has any fog. Now it asks eight, and taking it five. `LiveTableTest` counts them.

In a laptop of eight cores, with the server, the database and the eight people in it, and the processor half busy with other things:

| | Half of them | 95 of each 100 | The slowest |
|---|---|---|---|
| A change on the map, with everybody moving at once | 31 ms | 89 ms | 234 ms |
| A page, meanwhile | 39 ms | 94 ms | 144 ms |
| Taking a token, when nobody else does anything | 19 ms | 33 ms | 43 ms |
| Moving it | 24 ms | 44 ms | 58 ms |

Nobody lost the connection and nothing was refused, with some 500 messages in a second. With the processor full of other things, or with Taverna just opened, the same evening took from two to twenty times longer. So before believing that something is slow, look at what else the PC is doing.

The biggest campaign that fits in a file, with 40,000 rolls and 8,000 texts, is saved in 6 seconds and brought in 21. The server never needed more than 300 MB of its 512, and the others waited 0.7 seconds at most.

## Where to look when it is slow

1. «Cómo va Taverna» says whether it is the server, or only somebody's device. Under 25 images in a second it is the graphics card, or a browser that is not using it.
2. If the server is slow, the drawing of the last day says since when, and how many people there were.
3. The database can say what it takes long to answer. Inside of its container: `alter system set log_min_duration_statement = '50ms'; select pg_reload_conf();`, and then `docker logs`. `alter system reset log_min_duration_statement` leaves it as it was.
4. In a PC that is busy with something else, everything takes longer. Each question to the database goes through Docker, and with the processor full that is three milliseconds instead of half of one.
