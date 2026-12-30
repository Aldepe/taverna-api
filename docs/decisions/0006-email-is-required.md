# 0006. Email is required, and the account comes after the link

- Status: accepted. Since [0024](0024-taverna-works-without-mail.md), Taverna also works without email
- Date: 2026-12-29

## Context

Somebody will forget the password an hour before a session. Taverna has no administrator that could give them a new one, because the roles belong to each campaign.

## Options

| | For | Against |
|---|---|---|
| **Email is required** | Every address is real and everybody recovers the password alone | Taverna does not start until there is a mail server in the settings |
| Email is optional | It works from the first minute | Two ways of doing the same thing, and the one without email depends on who has the PC |
| Without email | Less code | Nobody checks the addresses, and every lost password ends in the hands of the same person |

## Decision

- Without a mail server in the settings, the server does not start. The first `start` asks for it and sends a test message before saving anything.
- If the mail server fails later, Taverna still starts and the game goes on. Only new accounts and lost passwords have to wait.
- The account is created after opening the link, not before. First comes the address, then the message, and only then the name and the password.
- The answer is the same whether the address has an account or not. The person finds out in the message, which only the owner of the address can read.
- The links work once and for one hour. The database only has their hash, and the secret travels after the `#`, which browsers do not send to any server and does not end up in a log.
- After a reset the person signs in as always. The link changes the password and nothing else.
- In development and in the tests the messages go to Mailpit, which shows them in a page and never delivers them.

## Why

Creating the account at the end leaves nothing half done: there are no accounts waiting to be confirmed, nobody can book the address of another person, and there is no "send it again" with its own rules. Asking for the message again is simply starting again.

## What it costs

- Taverna depends on somebody else's server. A Gmail account with an app password is enough. The personal accounts of Outlook no longer let programs send with a password.
- The message with the link is sent while the person waits, and meanwhile the request holds a connection to the database. With a handful of people it does not matter. With many, the messages should go to a table and be sent apart.
- The message to reset a password is sent in the background, so that the time of the answer does not say whether there is an account. If it fails, only the log knows.
