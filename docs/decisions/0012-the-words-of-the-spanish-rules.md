# 0012. The words of the Spanish rules

- Status: accepted
- Date: 2026-12-29

## Context

Taverna is in Spanish and follows the rules of 2024. Each group has its own words for the same things, and the English books measure in feet.

## Decision

- The words are the ones of the *Documento de referencia del sistema 5.2.1*, the official translation: «asalto» for a round, «estado» for a condition, «maltrecho» for somebody with half of their health or less.
- Distances are in metres, and a square is 1.5 m. The grid of each map keeps its metres instead of its feet.
- In the code the words are in English, like everything else.
- What each state does is explained with words of our own, in the web.

## Why

Whoever has the book in front of them finds the same words on the screen.

## What it costs

- That document has the licence CC-BY-4.0, which asks to say where it comes from. It is said in the README of `taverna-web` and in the page about the server. The catalogue of phase 5 will need it in more places.
- Whoever plays with English books has to divide by three and take away a little.
