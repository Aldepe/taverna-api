# 0029. What fails has a code, and somebody who looks after it

- Status: accepted
- Date: 2026-12-31

## Context

When something failed, the player saw "something has gone wrong", the reason went to a file in the PC of the DM, and nobody ever read that file.

## Options

| | For | Against |
|---|---|---|
| Sentry or something like it | It does it all | It is another service, with the names of the players in it |
| **A table of our own and a page to read it** | Everything stays in the PC. It knows what a campaign is | There is nobody else to maintain it |
| Only the log | Nothing to do | It is what there was |

## Decision

- What nobody expected gets a code of four letters. Whoever was there sees it, and it is enough to find what happened.
- The same mistake is one line, with how many times it has happened. It does not matter who it happened to: what counts is the kind of mistake and the place in the code. After 30 days it is forgotten.
- The browsers tell what fails in them too, at most ten things for each page and thirty in a quarter of an hour.
- Only one account sees them: the **keeper**, who is whoever has Taverna in their PC. It is the first account, because it can only be made from there. It has nothing to do with being a DM.
- The log is structured (ECS) and each request has a mark, which also goes in the header `X-Request-Id`.
- If the keeper deletes their account, `recover.bat` lets whoever has the PC choose another one.

## Why

A player says "it says K7F2", and that is all that is needed.

## What it costs

- The message of a mistake can have something private in it, such as the name of a page. It does not leave the PC, and only the keeper reads it.
