import fs from 'node:fs';

/** What everything is called in English, and the ids that it has in the public API. */
const NAMES = JSON.parse(fs.readFileSync(new URL('names.json', import.meta.url), 'utf8'));

/**
 * The id of an entry is its name in English, which is the same in every language. Some entries of the document are
 * several in the public API, one for each form of the creature: "covers" says which, so that nobody gets them twice.
 */
export function known(kind, name) {
    const names = englishOf(kind, name);
    if (!names) {
        throw new Error(`Nobody has written what "${name}" (${kind}) is in English`);
    }
    return names;
}

export function englishOf(kind, name) {
    const [english, ...covers] = NAMES[kind][name] ?? [];
    return english && { id: slug(english), name, english, covers };
}

/** From "Bigby's Hand" to "bigbys-hand". */
export const slug = (text) =>
    text
        .normalize('NFD')
        .replace(/[\u0300-\u036f’']/g, '')
        .toLowerCase()
        .replace(/[^a-z0-9]+/g, '-')
        .replace(/^-|-$/g, '');
