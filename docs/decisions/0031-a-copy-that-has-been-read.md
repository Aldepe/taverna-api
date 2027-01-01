# 0031. A copy is good when somebody has read it

- Status: accepted
- Date: 2026-12-31

## Context

Everything that a group has played is in one disk. It has to be possible to lose the disk, to regret something from last week, and to go back after an update that went wrong.

## Options

Where else they go, besides the PC:

| | For | Against |
|---|---|---|
| **A folder that somebody chooses, such as the one of OneDrive** | There is nothing to install, and it is out of the PC | It is only as private as that folder |
| A disk that is plugged in from time to time | Nobody else has it | Somebody has to remember |
| A storage of the cloud | Made for this | An account, a key and a bill |

## Decision

- A copy is a folder with the database (`pg_dump`), the list of its images and what it is. **The images never change, so all the copies share one folder of them** and each new copy only brings the new ones.
- It is made by itself ten minutes after everybody has left, every hour in a long evening, once a day if there is anything new, and before updating, closing or going back.
- It knows whether there is something new without asking every module: PostgreSQL counts the changes of each table, and a view adds them up.
- **Each copy is restored in another database and its rows are counted.** Only then is it good. In the middle of an evening that is left for the next one.
- All of the last day stay, one for each day of two weeks, one for each week of two months, and the ones that somebody has asked for, half a year. The last one always stays.
- With `COPIES_AWAY`, they go to another folder too. If it is a disk and it is not connected, they go when it is.
- `restore.bat` puts everything as it was. First it makes a copy of what there is now, and it only changes the databases when the old one has been read completely.
- The passwords are not in the copies in any way that works, and neither are the open sessions nor the links.

## Why

A copy that has never been read is only a hope.

## What it costs

- The copies are not encrypted. Whoever can read that folder can read the campaigns.
