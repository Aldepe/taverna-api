# 0035. Looking for holes, from inside and from outside

- Status: accepted
- Date: 2026-12-31

## Context

Taverna is on the Internet, in the PC of somebody. The tests check what we thought of. Something has to look for what we did not.

## Options

| | For | Against |
|---|---|---|
| **Free tools that run with the rest of the checks** | They look every time, and nobody has to remember | They also find things that are not |
| Somebody who does it once | They think | It gets old with the next change |

## Decision

- **CodeQL**, in both repositories, with each change and once a week. It follows what a person sends until where it is used.
- **find-sec-bugs**, inside of SpotBugs, in `mvnw verify`. What is not a hole is written down with its reason in `config/spotbugs-exclude.xml`.
- **OWASP ZAP**, by hand and against a copy without real data, when there is a new way in.
- **k6**: an evening with eight people. It fails when 95 of each 100 answers take more than a tenth of a second at the table. See [performance](../performance.md).
- **PIT**, by hand: it changes the code on purpose and sees whether a test notices.
- GitHub tells when a library that we use has a known hole. The weekly check of the dependencies (OSV) stays.

## Why

None of them finds everything, and each one looks in a different place.

## What it costs

- Some minutes more in each change, and reading what they say.
