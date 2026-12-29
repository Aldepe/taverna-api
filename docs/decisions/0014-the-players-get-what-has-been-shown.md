# 0014. The players get what has been shown to them, and it stays

- Status: accepted
- Date: 2026-12-29

## Context

During a game the DM shows a scene, then somebody who comes in, later a letter that only one of the players finds. Everybody has to see it at once, and nobody can find out that there was something else. A month later somebody asks what the captain's name was.

## Options

For what has been shown:

| | For | Against |
|---|---|---|
| **It stays in a diary of each player** | Nobody has to ask, and the DM can take something back | What is shown by mistake is there until somebody notices |
| It disappears with the scene | More mystery | In a month nobody remembers the clues |
| The DM decides it each time | Full control | One more question for each thing, in the middle of the game |

For the notes that a player does not share:

| | For | Against |
|---|---|---|
| Only who writes them | They can write anything | The DM does not know what they have understood |
| **The DM too** | The DM can adjust the story | They will write less, and they have to be told |

## Decision

- Each page and each piece knows its **readers**: nobody, everybody, or some players. A player sees a piece when both the piece and its page have been shown to them. The DM sees everything.
- **The diary is not a copy.** It is the same story, read by somebody who only sees a part. If the DM corrects a text or takes it back, it changes in the diary too.
- What is not for everybody says so on the screen, so that nobody reads it aloud by accident. It does not say who else has it, or a player would notice when somebody else is told. The others get nothing at all, not even a message without content.
- **Showing a link also shows the page it leads to**: the title for the players and the picture, and the rest stays closed. A document is shown with everything that is written in it.
- A text can mention a page that a player does not know yet. For them the name is only a word, without an identifier behind it.
- The **stage** is what is on the screen of everybody: one scene, or none, and then the map is there. Putting a map on the table takes the scene away, in the same transaction, so "to the map" is one click. The table only says that it has a new map. It does not know what a scene is.
- While a session is open, the scenes that are shown and the people who come are written down in it.
- A note belongs to whoever writes it. The DM can read all of them, and the web always says it next to the note. When it is shared, everybody at the table can read it and change it. The version says whether somebody was quicker.

As in the table (0008), each person gets their own message with what they can see, only after it has been saved, and nothing if nothing changes for them. The message brings the whole page as it is for that person. After a cut, the web asks for everything again. Since the messages come in order and whole, there is nothing to add up, and a stamp would only tell the players that the DM is writing something.

## Why

The usual way to do this is to send the page and hide some parts of it in the browser. Then the secrets are one key away, and any player who is a little curious finds them. Here the answer of the server simply does not have them.

## What it costs

- Each change compares what each connected person saw before with what they see now. With six people it is nothing. With hundreds it would have to be prepared once for each group of readers.
- Two pieces of the same page have two versions, so writing in one does not disturb the other. In a shared note, the second person who saves gets a warning and has to choose. Writing at the same time as in a shared document needs an algorithm that puts the changes together, such as the one that ProseMirror already has. It can come if it is missed.
- If a player leaves the campaign, their notes stay, in case they come back. They go with their account.
