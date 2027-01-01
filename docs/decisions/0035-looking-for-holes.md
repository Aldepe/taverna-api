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
- **k6**: an evening with eight people. It fails when 95 of each 100 changes at the table take more than two tenths of a second. See [performance](../performance.md).
- **PIT**, by hand: it changes the code on purpose and sees whether a test notices.
- GitHub tells when a library that we use has a known hole. The weekly check of the dependencies (OSV) stays.

## Why

None of them finds everything, and each one looks in a different place.

## What they found the first time

| Who | What |
|---|---|
| CodeQL | A player could roll the damage of a spell with a slot of level 20. The page does not let anybody do it, but the server did |
| find-sec-bugs | Two patterns took from one second to half a minute with a text made on purpose |
| ZAP | An upload that was cut counted as a failure of Taverna |
| Writing nonsense in every column of a file | A page inside of itself, or an image two thousand million pixels wide, and the server never ended |
| A file with fifteen million empty things | It needed more memory than the server has |
| PIT | The quick tests notice 86 of each 100 changes in what they run. They did not notice when a page said where somebody is going to come out. The code was right, and only the test was missing |

All of it has a test now.

## What it costs

- Some minutes more in each change, and reading what they say.
