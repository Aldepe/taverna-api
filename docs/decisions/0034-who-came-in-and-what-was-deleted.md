# 0034. Who came in and what was deleted

- Status: accepted
- Date: 2026-12-31

## Context

When something is missing, or a password does not work, the keeper wants to know what happened. The log of the server knows, but only whoever reads code finds anything in it.

## Decision

- A module, `logbook`, with one line for each thing that matters: coming in, a wrong password, another password, an account that begins or ends, joining or leaving a campaign, deleting, bringing back, and campaigns that go out or come in a file.
- Several in a row are one line: a connection that is cut five times is one visit, and seven wrong passwords are "7 times".
- It says whether they were at home or on the Internet, and with which browser. **It never says the address**, because nobody needs it.
- Only the keeper reads it. If they do not direct that campaign, they see that somebody deleted a page, and not what it was called: it could be how the story ends.
- A line goes with what it tells. If that is undone, the line is too. The wrong passwords are the only exception.
- It stays for half a year.

## Why

It is for a group of friends, so it says what happened, and not everything that everybody does.

## What it costs

- Whoever has the PC can change it, as anything else in the database. It is to remember, and not to prove anything.
