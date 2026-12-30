# 0024. Taverna works without mail

- Status: accepted. It replaces [0006](0006-email-is-required.md) where it says that email is required
- Date: 2026-12-30

## Context

The first time that somebody wanted to play for real, Taverna asked for an account that could send messages, and Google did not let them create the password that programs need. It asks for the verification in two steps first, and it does not give one to the accounts of a company or a school. So nobody could play.

## Options

| | For | Against |
|---|---|---|
| **Without an account it works too, and with one it uses it** | `start.bat` asks nothing. An invitation is enough | There are two ways of opening an account |
| Another company that sends the messages | Everything stays as it was | One more account, and nobody knows if its messages end in the spam |
| Sign in with Google to send them | No password to copy | Each person would have to register Taverna in Google before |

## Decision

- **Without a mail account, the invitation is enough.** The server gives the secret of the link to whoever asks for it, and the web goes on to the name and the password. Everything else is the same: the link works once, and it needs an invitation, or to be the first one and to be near (0023).
- **A lost password is a matter of whoever has the PC.** `recover.bat` makes a link there, for an hour, and they send it by the chat of the group. It writes directly in the database, so there is no new door on the Internet.
- The server says whether it sends messages, and the web does not promise any when it does not.
- `mail.bat` chooses the account that sends them, with the same test message as before, or stops sending them.

## Why

What the DM wants is to play this evening. An address that has been checked is worth less than that at a table where everybody knows each other.

## What it costs

- Nobody checks that an address belongs to whoever writes it. If some day there is a mail account, a link to change the password goes to the address that they wrote.
- Whoever has an invitation can find out whether an address already has an account.
