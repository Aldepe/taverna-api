# 0020. What a feature does is data

- Status: accepted
- Date: 2026-12-30

## Context

There are 12 classes, 12 subclasses, 11 species, 4 backgrounds and 17 feats in the documents. Between all of them they have 279 features, and most of them change something: "+1 to the armour class while wearing armour", "advantage against poison", "twice between long rests". The open books bring a lot more.

## Options

| | For | Against |
|---|---|---|
| **A short list of kinds of change, and each feature says which ones it has** | A new subclass is a file and not a class of Java. The same code works out all of them | Something very strange may not fit in any |
| A piece of code for each feature | Everything fits | Hundreds of them, and none for what a DM writes |
| Only the text | Nothing to build | The player does the sums |

## Decision

- The words for all of this are in a module of their own, `rulebook`: changes, choices, dice, amounts that grow with the level. It has no logic of the application, and any module can use it, as with `shared`.
- There are 17 kinds of **change**, such as a proficiency, a bonus with its condition, a resistance, a resource with when it comes back, or a spell that is always prepared.
- A **choice** says how many, of what, and what there is to choose from, which is only a suggestion. What somebody picks can have changes and choices of its own.
- `tools/srd` reads the text of each feature from the document. What it changes is written by hand in the same tool, in `changes.mjs`, and both go together to the catalogue. `ReckonerTest` checks the result with whole characters.
- In the open books, only the sentences that all of them write in the same way become changes. The rest stays in the text, where anybody can read it.

## Why

The books always say the same twenty things with different names. It is better to understand those twenty well.

## What it costs

- 95 of those features only have their text. Some, such as the spells of each class, are worked out somewhere else. The others depend on what happens in the story, such as "when a friend next to you is hit", so the sheet shows them and somebody has to remember.
