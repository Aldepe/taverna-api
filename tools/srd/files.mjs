import { createHash } from 'node:crypto';
import fs from 'node:fs';

/** With another document, the pages and the corrections would not be the same. */
export function mustBe(file, expected) {
    if (!file) {
        console.error('It needs the document in PDF. The README says which one, and where it is.');
        process.exit(1);
    }
    const hash = createHash('sha256').update(fs.readFileSync(file)).digest('hex');
    if (hash !== expected) {
        console.error(
            `This is not the document that the tool knows how to read. Its SHA-256 is ${hash}`,
        );
        process.exit(1);
    }
}

/** Each kind in its file, and one entry in each line, so that a correction is a change of one line. */
export function write(folder, everything) {
    fs.mkdirSync(folder, { recursive: true });
    for (const [name, entries] of Object.entries(everything)) {
        const ids = new Set(entries.map(({ id }) => id));
        if (ids.size < entries.length) {
            throw new Error(`Two of the ${name} have the same id`);
        }
        const lines = entries.sort(byId).map((entry) => `${JSON.stringify(inTwoParts(entry))}\n`);
        fs.writeFileSync(new URL(`${name}.jsonl`, folder), lines.join(''));
        console.log(`${String(entries.length).padStart(4)} ${name}`);
    }
}

/** What it is, and its sheet with the shape that it has in the database. */
function inTwoParts({ id, name, english = '', covers = [], page, ...sheet }) {
    return { id, name, english, covers, page, sheet };
}

function byId(one, other) {
    return one.id < other.id ? -1 : 1;
}
