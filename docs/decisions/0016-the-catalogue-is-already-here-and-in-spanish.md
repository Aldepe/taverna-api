# 0016. The catalogue is already here, and in Spanish

- Status: accepted
- Date: 2026-12-30

## Context

Nobody should have to type the numbers of a goblin. The rules of 2024 can be used by anybody: Wizards of the Coast publishes a document with a good part of them, the SRD 5.2.1, with a Creative Commons licence, and also in Spanish. There is a public API with the same contents too, [dnd5eapi.co](https://www.dnd5eapi.co), only in English and in feet.

## Options

| | For | Against |
|---|---|---|
| **The Spanish document inside the application, and the public API behind it** | All of it in Spanish and in metres from the first start, also without internet | Somebody has to read a PDF of 398 pages, and read it again if there is another version |
| Only the public API | It already comes as data | In English and in feet, and empty until the first connection |
| The API, translated by a machine | In Spanish without the PDF | The names would not be the ones of the books, and nobody would have looked at them |

## Decision

- A small tool, `tools/srd`, reads the PDF and writes five files with one entry in each line: 331 monsters, 339 spells, 157 things to buy, 258 magic items and 308 rules. They are part of the application. The tool is only needed again when the document changes.
- When the server starts, it puts them in the database, unless they are the ones that are already there.
- **Each entry knows which ids it has in the public API.** Once a week, or when the DM asks for it, the server gets the lists of the API and downloads only what is not in Spanish yet. What comes from there says that it is in English.
- Both of them are a `ContentProviderPort`. A third one would be another class, and nothing else would have to change.
- **Nobody ever searches in the API.** Every search is in the database of the application. If the API does not answer, everything goes on as it was, and the DM can see when it worked for the last time and what went wrong.
- Only the server talks to it, always to the same address and without following it anywhere else, with a limit of time, of size and of how often.
- What the licence asks for is where it can be read: at the end of the catalogue, with the words that the document itself gives.

## Why

People play in Spanish, with the names of the Spanish books. The document has them, and the letters of the PDF say what each thing is: bold and italics is a trait, bold with a colon is a number. Every number of the monsters and of the spells was compared with the English data of Open5e, and each difference was looked at in the PDF. The document was right in all of them but one, a minus sign that is missing, and that is written down in `tools/srd/corrections.mjs`.

## What it costs

- Today the public API has nothing that is not already in Spanish, so it adds nothing. It is there for what comes later.
- Neither of them says where each monster lives, so that cannot be a filter.
- The document is not the whole game. The beholder and the mind flayer, for example, are not in it, and never will be. The DM can write their own monsters.
- The application is 1.5 MB bigger.
