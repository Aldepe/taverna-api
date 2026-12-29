# 0008. The table is live, and each person gets only what they can see

- Status: accepted
- Date: 2026-12-29

## Context

Several people move things on the same map at once, from PCs and tablets, over a Wi-Fi that sometimes fails. The DM hides monsters there, and a player must not find out about them, not even by looking at what travels through the network.

## Options

| | For | Against |
|---|---|---|
| **STOMP over WebSocket** | Spring already has the channels, the errors and the heartbeat that notices a cut. It adds 6 kB to the web | Its rules have to be followed, and its simple broker only knows the people connected to this server |
| WebSocket with messages of our own | Fewer pieces, and nothing to learn | The channels, the confirmations and the heartbeats are ours to write and to maintain |
| Normal requests, and server-sent events to hear about the others | It uses what there is | Dragging a token would be one request for each step |

## Decision

**What goes where.** Reading, and what is prepared calmly, such as maps and images, is REST. What happens on the map while people play is a command through the WebSocket. Each command gets an answer: it is done, or why not.

**Nothing is told before it is saved.** The others hear about a change after its transaction has ended well. Only two things travel without being saved: a token while somebody has it in the hand, and pointing at a place.

**One change at a time.** In each campaign a change waits until the one before has been told, so everybody sees them in the same order. Each one carries a stamp that always grows. It follows the clock, so it jumps: with a simple count, a player would notice a missing number and know that something hidden has moved.

**Each person gets their own message.** There is no channel for a map that somebody could listen to. The server goes through the people who are at the table and gives each one what they can see, or nothing. A hidden token that is shown arrives as if it had just been put there.

**A token is in one hand.** Whoever takes it first has it until they let go or lose the connection, and nobody else can take it. When it is moved without taking it, with the keyboard, the version says whether somebody was quicker.

**After a cut, everything again.** Coming back is the same as arriving: the web asks for the whole map and goes on from its stamp. Nothing keeps a list of what was missed.

## Why

The other ways of hiding things ask the web not to show them, and that is not hiding. With one message for each person the rule is in one place, next to the token, and it is a plain function that a test can go through. The fog of the later phases, where each player sees a different part, only has to change that function.

Asking for the whole map again looks wasteful, but it is some hundreds of kilobytes at most, because the images are already in the browser. A list of missed changes would be a second way of getting to the same place, and one day they would not agree.

## How it goes

With six people moving tokens at once on the PC where this was written, the others see each step of a token after 4 ms, and where it is finally left, once it is saved, after 35. Nineteen times out of twenty it is less than 8 and 56.

## What it costs

- Who is at the table and what is in each hand lives in the memory of the server. If it restarts, everybody comes back by themselves in a few seconds. With several servers, both would have to go to something shared, such as Redis, and the simple broker would give way to RabbitMQ.
- Five people at a table mean up to five messages for each change. They are small, and it is the price of not having to trust anybody.
- A connection that freezes without closing takes about ten seconds to be noticed, because that is only known when three heartbeats are missing.
- What somebody was doing at the exact moment of the cut can be refused when they come back, if another person has touched the same token meanwhile.
