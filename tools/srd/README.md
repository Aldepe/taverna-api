# The rules in Spanish

This tool reads the System Reference Document 5.2.1 in Spanish and writes the files of the catalogue. They are already in the repository, in `src/main/resources/catalogue/srd-5.2.1-es`, so it is only needed to correct something or to read another version.

It needs Node 24 and the [PDF](https://media.dndbeyond.com/compendium-images/srd/5.2/SP_SRD_CC_v5.2.1.pdf), which is not in the repository.

```
npm ci
npm run extract -- SP_SRD_CC_v5.2.1.pdf
npm run check
```

`check` compares the numbers of every monster and every spell with the English data of [Open5e](https://open5e.com) and says what is different. Today it says this, and in all of it the document is right:

- The experience of the smallest animals is 10, and Open5e has 0.
- The archmage is worth 8000 points in both documents, although by its challenge they should be 8400.
- The saving throws of the mastiff and of the swarm of rats, and the constitution of the octopus.
- Some spells bring a creature with them, and Open5e does not have its dice.

## How it reads

A PDF does not say what each thing is, but this one was made with care: the size of the letters, the bold and the italics always mean the same. `lines.mjs` puts the letters in lines, `text.mjs` turns the lines into paragraphs, lists and tables, and there is a file for each kind of entry.

| File | What is in it |
|---|---|
| `names.json` | What everything is called in English, and its ids in the public API |
| `drawings.json` | Which drawing of [game-icons.net](https://game-icons.net) each monster has on its medal |
| `corrections.mjs` | What is wrong in the document itself |
