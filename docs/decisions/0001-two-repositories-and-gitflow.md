# 0001. Two repositories and GitFlow

- Status: accepted
- Date: 2026-12-28

## Context

The server is Java and the web is Angular. They share an API and nothing else: not the language, the tools or the reasons to change.

## Decision

- `taverna-api` and `taverna-web`, each with its own history, tests, CI and versions.
- GitFlow in both. The steps are in `CONTRIBUTING.md`.
- A change that needs both uses the same branch name in both.
- The scripts that start everything are in `taverna-api`, because the database and the server are here. They look for `taverna-web` in the folder next to it.

## Why

A new version of Angular does not make the Java tests run, and each history tells one story. If the web is ever replaced, or a second one appears, nothing has to be untangled.

## What it costs

Most features need two branches and two merges. The two repositories can also drift apart without anybody noticing, which is why there is a contract between them (0004) and why an update refuses to install two halves that do not match.
