# 0015. The database does the searching

- Status: accepted
- Date: 2026-12-29

## Context

In a long campaign the DM knows that the captain mentioned a ship, but not where. The players look for the same thing in their diary, and what they find must not include anything that they have not been shown.

## Options

| | For | Against |
|---|---|---|
| **PostgreSQL** | It is already there. It knows Spanish, and one query searches and checks the permissions | It does not forgive typing mistakes |
| The browser | The results are there while somebody types | It has to download the whole campaign first |
| A search engine, such as Meilisearch | It forgives mistakes and orders better | Another program to keep running, and a copy of the secrets outside the database |

## Decision

- PostgreSQL has its own configuration for this, `story`: it takes away the accents and then the endings, so "barco" finds "barcos" and "cancion" finds "canción".
- Each page and each piece keeps its words ready in a column that the database fills in by itself. There are **two columns**: one for the DM, and another one with only what a player could read. A player who writes "Elvira" must not find the woman who is soaking wet.
- The query looks at who is asking in the same place where it searches. What they cannot see is not found and then hidden: it is not found.
- Each word also finds the ones that begin like it, so the results appear while somebody is still typing.
- The text around a result comes in parts that say which one is the word. The web never gets HTML.

## Why

A campaign of years has some thousands of pieces, and PostgreSQL looks through them in milliseconds. A search engine would be the most complicated part of the whole application, to save a little on typing mistakes.

## What it costs

- A word with a mistake finds nothing. PostgreSQL has an extension that compares letters, `pg_trgm`, and that would be the next step before thinking of anything else.
- It needs the extension `unaccent`, which comes with PostgreSQL but has to be turned on. The first migration of this phase does it.
