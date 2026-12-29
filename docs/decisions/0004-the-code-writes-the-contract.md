# 0004. The code writes the contract

- Status: accepted
- Date: 2026-12-28

## Context

The server and the web live in different repositories. Without something in between, a renamed field is discovered in the middle of a session.

## Options

| | For | Against |
|---|---|---|
| **The code writes the contract, and the contract is in the repository** | It cannot lie about what the server does. Each change shows up in the diff | The design of the API comes after the code |
| The contract is written first and the code is generated from it | The API is designed on purpose, before anything exists | One more language to maintain, and generated code in the middle of ours |

## Decision

`docs/openapi.json` comes from the controllers and is saved in the repository. `ApiContractTest` fails when the two differ, so an API never changes by accident: accepting the change is a separate command.

The web keeps a copy and generates its client from it. An update compares both files and refuses to install a server and a web that expect different things.

## Why

One person writes both sides, so there is nobody to negotiate a contract with beforehand. What is needed is that no change goes unnoticed.

## What it costs

- A change in the API takes two steps: accept it here and bring it to the web with `npm run api:update`.
- OpenAPI only knows about requests and answers. The messages in real time (0008) are in the file too, among the types, so the web also generates them from there. What the file cannot say is where each one travels.
