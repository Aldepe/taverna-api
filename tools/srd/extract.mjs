import { createHash } from 'node:crypto';
import fs from 'node:fs';
import { readEquipment } from './equipment.mjs';
import { readHeroes } from './heroes.mjs';
import { readMagicItems } from './magic-items.mjs';
import { readMonsters } from './monsters.mjs';
import { readRules } from './rules.mjs';
import { readSpells } from './spells.mjs';

/** The Spanish one of April 2025. With another one, the pages and the corrections would not be the same. */
const DOCUMENT = '9ecc1b980016b104004424a4323a65cdd6b396fce4f12b49bc524ebbab8088b5';
const FOLDER = new URL('../../src/main/resources/catalogue/srd-5.2.1-es/', import.meta.url);

const [, , file] = process.argv;
if (!file) {
    console.error('Usage: npm run extract -- <SP_SRD_CC_v5.2.1.pdf>');
    process.exit(1);
}
const hash = createHash('sha256').update(fs.readFileSync(file)).digest('hex');
if (hash !== DOCUMENT) {
    console.error(
        `This is not the document that the tool knows how to read. Its SHA-256 is ${hash}`,
    );
    process.exit(1);
}

const everything = {
    monsters: await readMonsters(file),
    spells: await readSpells(file),
    equipment: await readEquipment(file),
    'magic-items': await readMagicItems(file),
    rules: await readRules(file),
    ...(await readHeroes(file)),
};

fs.mkdirSync(FOLDER, { recursive: true });
for (const [name, entries] of Object.entries(everything)) {
    const ids = new Set(entries.map(({ id }) => id));
    if (ids.size < entries.length) {
        throw new Error(`Two of the ${name} have the same id`);
    }
    // One in each line, so that a correction is a change of one line.
    const lines = entries.sort(byId).map((entry) => `${JSON.stringify(inTwoParts(entry))}\n`);
    fs.writeFileSync(new URL(`${name}.jsonl`, FOLDER), lines.join(''));
    console.log(`${String(entries.length).padStart(4)} ${name}`);
}

/** What it is, and its sheet with the shape that it has in the database. */
function inTwoParts({ id, name, english = '', covers = [], page, ...sheet }) {
    return { id, name, english, covers, page, sheet };
}

function byId(one, other) {
    return one.id < other.id ? -1 : 1;
}
