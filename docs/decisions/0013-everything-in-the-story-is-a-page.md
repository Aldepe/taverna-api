# 0013. Everything in the story is a page

- Status: accepted
- Date: 2026-12-29

## Context

A DM prepares chapters, scenes, people, places, factions, quests, objects, documents and sessions. All of them have a name, maybe a picture, some text for the players, some notes that nobody else can read, and secrets that come out one day. They also point at each other: the lighthouse keeper is in a scene, belongs to a faction and wrote a letter.

## Options

| | For | Against |
|---|---|---|
| **One kind of page, with a type and a list of pieces** | One rule about who sees what, one editor and one search for everything. Another type costs one line | What only one type has, such as the goals of a quest, needs its own kind of piece |
| A table for each thing | Each one has exactly its columns, and the database checks them | The same code eight times, and eight places to get wrong what the players see |
| A free document for each page, with everything inside | The most freedom to write | The secret and what surrounds it are in the same text, and it has to be cut out well each time |

## Decision

- A **page** has a type, a title, a picture, tags and its place in the story. A scene also has a map and what floats in the air when it is shown. A session has a date.
- A page is a list of **pieces**. A piece is a text to read aloud, a note of the DM, a secret, a picture, a link to another page, a goal of a quest or something to prepare for a session. Only the first ones can be shown: a note and a task never can, and that depends on what they are and not on a switch that somebody can leave on.
- A page can have **another title for the players**. For the DM she is "Elvira, the keeper". They only know "a woman who is soaking wet", until the DM changes it.
- An act has chapters, a chapter has scenes, and a place can be inside another one. Everything else is loose. If a chapter is deleted, its scenes stay without one.
- **A session is one evening of play, and not a folder.** The scenes live in their chapters, and the session has links to the ones that the DM wants to play. What does not fit in tonight does not have to be moved anywhere.
- The texts are saved as text, with a few marks of Markdown: bold, italics, a heading, lists, and `[Elvira](page:...)` to point at another page. The identifiers inside are also saved apart, to know where each page is mentioned.

## Why

The expensive mistake in this module is showing a secret. With one kind of page there is only one function that decides it, and it can be tested from top to bottom. The pieces also match how a DM works: reads a paragraph, looks at a note, brings somebody in, and later reads another paragraph.

The marks can be read by a person in the database, and in ten years by any other program. A format of the editor would tie the texts to that editor.

## What it costs

- The database cannot say that only a scene has a map. The page checks it when it is created.
- Reading a page brings all its pieces, also to change a comma. They are some kilobytes.
- A link says "she is here", and not yet "she is the sister of". The graph of relations of a later phase can use a piece like this one with a name on it.
