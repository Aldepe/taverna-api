# 0017. A sheet is a document with columns next to it

- Status: accepted
- Date: 2026-12-30

## Context

A dragon has around a hundred data, and half of them are lists of texts. A spell has others, and a rule is only a text. The DM wants to look for "beasts, challenge 1 or less", and also to change a goblin a little and keep it for other campaigns.

## Options

| | For | Against |
|---|---|---|
| **A document with the whole sheet, and columns for what is searched** | It is read and saved in one go. Another kind of sheet does not touch the database | The database does not check what is inside |
| A table for each kind, and more tables for their lists | The database checks everything | Around fifteen tables, and seven queries to show a goblin |
| Only documents | The least work | Searching inside them is slow and hard to read |

## Decision

- There is one table, `entry`. The sheet is a `jsonb`. Next to it are only the columns that are used to search, to filter and to put in order: the name in Spanish and in English, the type, the challenge, the level, the school, the rarity and a few more.
- The domain has a class for each kind of sheet, and it is the one that checks the inside, both when somebody writes it and when it is read.
- **The id of an entry comes from its source and from its name there**, so it is the same in every installation. An encounter can travel in a copy of a campaign and still find its goblins.
- Each one keeps where it comes from, its id there, the ruleset, the version, the language, the licence and when it arrived.
- **What comes from a source is never changed by anybody.** To change a goblin, the DM makes a copy, which is theirs and remembers which one it came from. It belongs to the account and not to a campaign, so it is in all the ones that this person directs.
- **The bestiary is only for the DM.** For a player it does not exist, not in the lists, not in a search and not by its address. Spells, things and rules are for everybody.

## Why

A sheet is always shown whole, so there is nothing to win by cutting it into pieces. And only a few of its data are ever a question.

## What it costs

- If the shape of a sheet changes, the ones that are saved have to be written again. The ones of the document come back by themselves the next time that the server starts. The ones of the people need a migration.
- The columns repeat something that is already inside the document. They are only written in one place, from the sheet itself.
