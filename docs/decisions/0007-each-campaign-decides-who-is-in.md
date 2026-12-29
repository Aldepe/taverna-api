# 0007. Each campaign decides who is in

- Status: accepted
- Date: 2026-12-29

## Context

The same person can be the DM of one campaign and a player in another. Later there will be secrets in each of them: hidden maps, notes and monsters.

## Decision

**Roles**

- The role, DM or player, belongs to the membership in a campaign. An account has no role, so there is no administrator who can see everything.
- For somebody who is not in a campaign, it does not exist: the answer is a 404, the same as for one that was never created. A player who tries something of the DM gets a 403, because they already know the campaign is there.
- Every use case checks this by itself. The web hides the buttons, but that is only for clarity.
- A campaign has one DM, who cannot leave it. They can delete it.

**Invitations**

| | For | Against |
|---|---|---|
| **A link** | Impossible to guess, and it opens with a tap | Whoever has it can pass it on |
| A short code | It can be dictated at the table | Short enough to guess, so it would have to expire in minutes |
| The address of the player | Only that person gets in | They need an account first, and it tells who has one |

- An invitation is a link that lasts 7 days and works for 5 people, unless the DM says otherwise. It can be cancelled at any moment.
- Its uses are counted with the row locked, so two people cannot take the last one.
- Whoever is already in does not spend a use.

**Accounts**

- The first account is free, because somebody has to begin. After that an invitation is needed, both to ask for the message and to create the account.
- `identity` only asks "does this invitation work?" through an interface, and `campaigns` answers. The accounts do not know what a campaign is.

## Why

Checking the membership in one place for each action, close to the data, is what will keep the secrets of the next phases safe. A filter by address in front of everything looks simpler, but it cannot tell a map that is hidden from one that is not.

## What it costs

- The link of an invitation is saved as it is, not as a hash, because the DM needs to copy it again and it is going to be pasted in a group chat anyway. The links that open an account are only saved as a hash.
- A friend who wants to be the DM of their own campaign needs an invitation to somebody else's first.
- Handing a campaign over to another DM is not possible yet.
