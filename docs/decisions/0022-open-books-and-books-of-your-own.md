# 0022. Open books come when somebody wants them, and yours are pasted

- Status: accepted
- Date: 2026-12-30

## Context

The free document has one subclass for each class. The people who play have their books at home, with a lot more, and those are not free. Other publishers do let anybody use theirs.

## Options for the ones that are not free

| | For | Against |
|---|---|---|
| Take them from some page of the web | Everything would be there | It is not ours to give, and Taverna is public |
| **The DM pastes the text of the book that they have** | It is their copy, for their table, and it never leaves their PC | Somebody has to copy and paste |
| Say that it is not possible | Nothing to build | They would go back to the paper |

## Options for the open ones

| | For | Against |
|---|---|---|
| Inside of the repository, as the document | It works without Internet | 5,000 entries in English that most tables do not want, and each licence with its conditions |
| **From [Open5e](https://open5e.com), when a DM chooses a book** | Nobody has what they did not ask for | The first time it needs Internet |

## Decision

- There is a list of 18 books that Open5e has with an open licence: who publishes each one, which licence it has and how much there is in it. The DM adds the ones that they want. They come from there to the database of this server, and it is not asked again.
- They are in English and nearly all of them are for the rules of 2014, and both things are said in the lists, where they can be left out. The server only knows that address, and its answers have a limit.
- A book belongs to the account of the DM, as their monsters do (0017), so it is in all of their campaigns. The players can choose from it.
- Whatever a DM writes or pastes is the same kind of entry as the ones of the document. The browser cuts the text, and the server only sees the pieces.
- An entry that a character is using cannot be deleted.
- The document of 2014 is free too. Six monsters and two species are only there, so those are also in the catalogue, and they say it.

## Why

A program that anybody can download must not carry what is not free. But a person can use their own book in their own house in the way that they like.

## What it costs

- If Open5e is not there, no more books can be added. The ones that had come still work.
- What is pasted only has its text and its levels. Its numbers are put by hand in the sheet.
