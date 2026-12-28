# 0002. One application made of modules with hexagonal layers

- Status: accepted
- Date: 2026-12-28

## Context

Taverna will grow in many directions: accounts, campaigns, characters, the D&D catalogue, maps, combat, worldbuilding, notes and real time. All of it runs on one PC. The rules of the game should not depend on how the data is stored or on which website the monsters come from.

## Options

| | For | Against |
|---|---|---|
| **Packages in one build, checked by tests** | One quick build. Moving code between modules is a normal refactor | The compiler does not stop anybody: the tests do |
| A Maven module for each layer | The domain cannot even compile with Spring in it | More build files, and combat and maps can still get mixed up inside each layer |
| A Maven module for each area | The strongest separation | About ten build files from the first day, slower builds, and every wrong guess about a boundary is expensive |

## Decision

Packages in one build. Each area is a package with `domain`, `application` and `infrastructure` inside, and dependencies go inwards.

- `domain` and `application` only know Java. A use case is a class marked with `@UseCase`: the platform creates it and runs each call in its own transaction, so the use case does not need to know Spring for that either.
- Ports are interfaces and end in `Port`. The use cases themselves have no interface, because there would only ever be one version of each.
- The classes of the domain and the ones that Hibernate stores are different, and the adapter translates between them.
- A module only uses what is directly in the package of another one, never its subpackages.

ArchUnit checks the layers and Spring Modulith checks the modules, in every build. A rule that is only written down ends up being broken.

## Why

The boundaries are still guesses. While that is true, being able to move them in five minutes is worth more than a compiler that defends them. Microservices were never an option: one person, one PC, and nothing to scale separately.

## What it costs

- There are more classes and more translation than in a simple CRUD.
- Somebody can write a forbidden import and not find out until the tests run.
- If a module ever needs stronger walls, it can become a Maven module. By then its boundary will have been checked for a long time, so it should mostly be a matter of moving folders.
