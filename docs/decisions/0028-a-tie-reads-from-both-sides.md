# 0028. A tie reads from both sides

- Status: accepted
- Date: 2026-12-31

## Context

The DM wants to see who has to do with whom. The pages already have links and mentions, but a link does not say anything: it could be a father, an enemy, or only somebody who was there.

## Options

| | For | Against |
|---|---|---|
| Words on the links that there are | Nothing new to learn | A link belongs to one page, and is shown with it. What two people are to each other belongs to both |
| **Something new, between two things** | It is written once and read on both pages | Another thing to write |
| A graph database | It is made for this | A campaign has some hundreds of ties. PostgreSQL does not notice them |

## Decision

- A tie goes from one thing to another and has two readings: Brais «es el padre de» Elvira, and Elvira «es hija de» Brais. Without the second one it reads the same from both sides.
- Each end is a page or the character of a player. It has one of seven kinds, which is only for its colour.
- The DM writes them. **Each player writes the ones of their character**, and says whether the others can know it. The DM always does.
- **A player only finds out about a tie when they know both ends and the tie itself.** When one of the three is missing they do not get anything: neither that it exists, nor how many there are.
- The links and the mentions come next to them, worked out from the pieces that each person can read. The web draws them thinner.
- They are in the module of the story, because they are about its pages, and they go away with them.

## Why

What two people are to each other is not something of one of them.

## What it costs

- If the DM writes a secret in the words of a tie that everybody can see, everybody reads it. The program cannot know that.
