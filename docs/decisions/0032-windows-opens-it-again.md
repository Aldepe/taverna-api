# 0032. Windows opens it again

- Status: accepted
- Date: 2026-12-31

## Context

One night it closed by itself, and nobody knew until the next day. There was nothing in the logs: something in the PC had closed it.

## Options

| | For | Against |
|---|---|---|
| A service of Windows | It is what they are for | It needs an administrator and another program, and it runs as somebody else |
| A window that is always open and looks | Simple | Somebody closes it |
| **A task that looks every minute** | It comes with Windows, it needs no permission, and nothing stays open | It takes up to a minute to notice |

## Decision

- `start.bat` writes that Taverna has to be open, and `stop.bat` that it does not. The task looks every minute: if it should be open and it does not answer three times in a row, it opens it again. Between tries it waits longer and longer, and after a few it says it with a notification.
- The task starts with the session of Windows, so after turning on the PC it is as it was.
- Before closing, whoever is inside is told, with a minute to finish. The page knows that it is not their connection, waits, and goes on where it was.
- The scripts ask the server for that with a secret that is in a file of the PC, and only from the PC itself.
- `WATCH=false` in the settings, and there is no task.

## Why

What closed it that night can happen again, and the players should not have to call anybody.

## What it costs

- A black window can be seen for an instant when it opens Taverna again.
