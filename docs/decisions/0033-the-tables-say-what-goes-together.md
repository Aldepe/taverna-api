# 0033. The tables say what goes together

- Status: accepted
- Date: 2026-12-31

## Context

A campaign has to go out in a file and come in again, whole. What somebody deletes has to stay for a while and come back as it was. Both need the same: to take some rows with everything that hangs from them, and to put them somewhere.

## Options

| | For | Against |
|---|---|---|
| Each module saves and reads its part | Each one knows what is theirs | Nine modules to write twice, and what is forgotten is only noticed when somebody needs it |
| **Following the foreign keys** | It is written once. A new table is already in it | It knows about tables, and not about pages or maps |
| A copy of the whole database for everything | It is already there | Nobody can give a campaign to a friend like that |

And for the deleted things, a column `deleted_at` in each table was thrown out at once: every question to the database would have to remember it, and the one that forgets shows a secret.

## Decision

- The module `archive` reads from the database itself which table leads to which, and what happens when a row goes. It has no list of tables.
- **The trash**: each module goes on deleting its things as always. The archive looks before and after, and keeps what has really gone, as it was, for 30 days. For the rest of Taverna what is there does not exist, so nothing can come out by mistake.
- **The file** (`.taverna`) is a ZIP with the rows, the images and what each part looks like. It also has the monsters and the rest that the DM had written, so it is enough by itself. The people are only names: no address and no password.
- It always comes in as a **new campaign**, with other identifiers, and whoever brings it is its DM. It cannot touch another one.
- The rows of an older version go through the same migrations as the database, in a corner that is thrown away.
- **Nobody trusts a file.** Only the tables of a campaign are accepted, every image is read again, and each module reads its part as if the DM had asked for it. If something does not make sense, nothing stays.
- The file has a seal that only this Taverna can make. With it, the players who were in the campaign are in it again. Without it, nobody is: anybody could have written their names there.
- A test fails when there is a table of the campaigns that its example does not have, so whoever adds one finds out.

## Why

What is written twice ends up being different.

## What it costs

- A whole campaign is in memory while it moves, although only once and as text. That is why there is only one at a time, and why they have a limit: 200,000 rows and 48 MB without the images, which is many years of playing. What is bigger is not saved, because nobody could open it again. The copies of everything have no limit.
- The drawings of a map do not go through the trash one by one. They would fill it.
