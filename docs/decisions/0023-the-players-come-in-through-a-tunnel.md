# 0023. The players come in through a tunnel

- Status: accepted
- Date: 2026-12-30

## Context

Taverna runs in the PC of the DM, and the players are in their own houses. Until now it only opened in that PC and in its network, without encryption. Decision 0005 left this for the day somebody wanted to play from far away.

## Options

| | For | Against |
|---|---|---|
| **A tunnel of [Tailscale](https://tailscale.com/kb/1223/funnel), which they call Funnel** | Free, with encryption, and always the same address. The players only open a link. The router stays as it is, and what travels is only opened in this PC | The DM needs an account. It is a beta, and nobody says how fast it can go |
| A domain and a tunnel of Cloudflare | An address of our own | The domain is paid every year, and Cloudflare opens what travels before sending it on |
| Two ports of the router | Nobody in the middle | Each router is different, some providers do not allow it, and the house is in sight of everybody |
| A private network, with Tailscale in every device | Nobody else even knows that it exists | Everybody has to install something and have an account, also in their phones |

## Decision

- `internet.bat` prepares it once: it installs Tailscale if it is not there, waits for the DM to sign in and to allow it, and changes the setting `INTERNET`. From then on, `start` opens the door and `stop` closes it.
- The PC is called `taverna` there. The names of the certificates are public for ever, and the one that Windows gives to a PC can say too much.
- **The server believes what the tunnel says about whoever comes in, and it believes nobody else.** The tunnel is in the same PC, so only the requests that come from this PC can say that they come from another place. With that, the cookies only travel with encryption, each person has their own attempts, and the table only opens from the address of Taverna.
- **The first account can only be opened from this PC or from its network.** On the Internet, somebody else could find a new Taverna before its owner opens it.
- With the new addresses, each house has millions of them. All the ones of a house count as one when somebody is guessing passwords.
- The search engines are asked not to keep it.
- Somebody with a domain of their own can still use it: they write it in `PUBLIC_ADDRESS`, and whatever brings people in only has to run in this PC.

## Why

The person who has to do something is the DM, once. For the players it is a link, as before.

It has been tried from the Internet, with the browsers of two players going out to it and coming back: the table opens in 2.6 seconds the first time and in one after that, a map of 5 MB arrives in two, and what one does is seen by the others in two tenths of a second.

## What it costs

- If Tailscale has a bad day, nobody comes in from outside. At home it goes on working.
- Every six months Tailscale asks the DM to sign in again.
- Anybody can see the page to sign in. Without an invitation they do not get any further.
