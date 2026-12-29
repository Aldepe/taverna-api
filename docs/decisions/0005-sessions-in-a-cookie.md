# 0005. The session is a cookie, and the server remembers it

- Status: accepted
- Date: 2026-12-29

## Context

Somebody signs in once and plays for hours, often from a tablet that other people pick up. In the next phase the same identity has to work for the messages in real time.

## Options

| | For | Against |
|---|---|---|
| **A cookie with a session in PostgreSQL** | It can be closed at once, also from another device. No script can read it. The browser also sends it when it opens a WebSocket | One more query for each request, and forms have to be protected against CSRF |
| A signed token (JWT) | The server stores nothing, which helps with a mobile app or with several servers | It works until it expires, whatever happens. The web has to keep it somewhere and send it by hand, also in real time |

## Decision

- Spring Session keeps the sessions in PostgreSQL, so restarting Taverna does not sign anybody out.
- The cookie is `HttpOnly` and `SameSite=Strict`. It is `Secure` when the request arrives through HTTPS.
- A session ends after 30 days without use and, whatever happens, the browser forgets it after 90.
- Signing in always creates a new session. Changing the password closes the other ones, and resetting it closes all of them.
- A session only stores plain texts: who it belongs to, the browser and the time. The rest is read from the database in each request, so an account that is deleted stops working at once, and an update of Spring cannot leave behind sessions that nobody is able to read.
- Every change needs a header that repeats the value of a second cookie, which another website cannot read. Spring checks it and Angular sends it.

## Why

What matters at a table is being able to say "close that one now", and a token cannot do that without a list of forbidden tokens, which is a session with extra steps.

## What it costs

- In the local network Taverna uses plain HTTP, so somebody in the same Wi-Fi with the right tools could read what travels, passwords included. That is why the network is closed by default and the README asks to open it only at home. A certificate that the phones of the players accept without warnings needs a domain or an application such as Tailscale, and that is a decision for the day somebody wants to play from far away.
- If there are ever several servers, they can share these sessions as they are. A mobile application could use them too.
