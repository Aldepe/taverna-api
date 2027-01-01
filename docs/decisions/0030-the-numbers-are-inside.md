# 0030. The numbers are inside of Taverna

- Status: accepted
- Date: 2026-12-31

## Context

Somebody has to know whether it is getting slow, whether the disk is full, and for whom it goes badly, before the evening begins.

## Options

| | For | Against |
|---|---|---|
| Prometheus and Grafana | What everybody uses. Any chart | Two more programs that are always open, in a PC that is also used for other things |
| **Micrometer, and a row every five minutes in PostgreSQL** | Nothing else to install or to update. It goes in the copies | Only the charts that we draw |

## Decision

- Micrometer measures inside, and every five minutes a row goes to the table `pulse`: how long the answers take (half of them, 95 of each 100 and the slowest), how many there have been, who was in, memory, processor and failures. It stays for a month.
- Every device says every thirty seconds how many frames it draws and how long the server takes to answer it. It is only kept in memory.
- With `INTERNET=true` it looks from outside every ten minutes, through the same address that the players use. As long as nobody can come in, it looks every minute.
- Four things call for the keeper: something has failed, there is no copy of yesterday, there is little disk left, or nobody can come in from the Internet. The last three also make a notification of Windows.
- A start of the server that does not say goodbye has been a fall. It is known because the row of that start says when it was last seen.

## Why

This runs in somebody's PC, for eight people. It has to look after itself.

## What it costs

- With several servers, each one would have its own numbers. There is only one (0003).
