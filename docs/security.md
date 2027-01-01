# What is protected, and from whom

Taverna runs in the PC of one of the players, and the others come in from the Internet. This is what somebody could want from it, and what is in their way. It is written to be corrected: when something changes, so does this page.

## What there is to lose

| What | Why it matters |
|---|---|
| The PC where it runs | It is somebody's PC, with everything else that they have in it |
| The passwords | Somebody uses the same one in other places |
| The secrets of a campaign | Without them there is no story |
| The campaigns themselves | Years of evenings |

## Who could want it

- **Somebody on the Internet** who finds the address. They have no account.
- **A player** who is curious. They have an account, they are in the campaign, and they know how to open the tools of the browser.
- **Somebody else's DM** in the same Taverna, who should not see the other campaigns.
- **A mistake**, which is the most likely one.

## Somebody on the Internet

| They could | What happens |
|---|---|
| Make an account | Without an invitation there are none. The first one can only be made from the PC or its network |
| Guess a password | Ten tries for each account and address in a quarter of an hour, a hundred for each account from anywhere, and each try is slow (Argon2). It takes as long when the account does not exist |
| Steal a session | The cookie cannot be read by the page, only travels to Taverna, and only with encryption. The database keeps the sessions, and changing the password closes them |
| Use the browser of a player from another page | The cookie does not go from other pages, each change needs a second secret (CSRF), and the live connection only accepts this same address |
| Send too much | A text cannot be over 1 MB, an image 20 MB, and a whole campaign 2 GB, straight to the disk and only from somebody with an account. Each thing has a limit for each quarter of an hour |
| Read what goes wrong | They only get a code. The reason stays inside |
| Talk to the database or to the scripts | The database only listens to this PC. The scripts show a secret that is in a file, and only from this PC |

## A curious player

- **What they cannot know never leaves the server.** It is not hidden in the page: it is not there. That is true for the hidden tokens, the health of the enemies, the pages, the ties, the parts of a map under the fog, and the rolls in secret. Not even how many there are.
- Each thing is asked for with its campaign, and the server checks that they are in it, and what they are in it, every time. To whoever is not in a campaign it says that it does not exist.
- The live connection goes through the same checks. Whoever sends what no page would is thrown out.
- An image is opened, measured and only given back as what it is, so it cannot be a page with a program in it.
- What people write is shown as text. The pages only run the programs that come with Taverna (CSP).

## A file with a campaign

It can come from anybody, so nothing in it is believed. [Decision 0033](decisions/0033-the-tables-say-what-goes-together.md) says how: other identifiers for everything, only the tables of a campaign, every image opened again, limits for what grows when it is unpacked, and nobody in the campaign unless this same Taverna sealed the file.

## The PC

- The server runs as a normal person of Windows, without any special permission.
- It talks to the database with a role that can only touch its own data. The one who can do everything there has no password and only works from inside the container.
- The passwords of the mail and of the database are in the folder of that person of Windows, which the others in the same PC cannot open. The one of the mail is also encrypted.
- It only goes out for two things: new monsters, once a week, from two addresses that are written in the settings, and seeing itself from outside. What somebody writes never becomes an address to go to.

## What is not protected

- **Whoever has the PC can read everything.** The campaigns are not encrypted in the disk, nor in the copies, nor in the files that a DM saves.
- There is no second step to sign in. A stolen password is enough, although only until it is changed.
- With `LOCAL_NETWORK=true` everything travels without encryption inside the house.
- Whoever has a link of invitation can use it. It ends by itself after some days, or after some people, and the DM can cancel it.
- Eight people that want to make it slow can do it.

## If something goes wrong

1. `stop.bat`, or `internet.bat` if it is enough that nobody comes in from outside.
2. «Cómo va Taverna» says who has come in, from where and with which browser. The log of the server, in `logs\taverna.log`, says the rest.
3. Changing a password closes the other sessions of that person.
4. `restore.bat` puts everything as it was.
