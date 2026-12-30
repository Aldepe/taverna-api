import fs from 'node:fs';

/** What is drawn on the medal of each monster: the name of a drawing, and the ones that have it. */
const DRAWINGS = JSON.parse(fs.readFileSync(new URL('drawings.json', import.meta.url), 'utf8'));

/** The colour behind the drawing. A dragon has its own, and the others the one of their type. */
const TYPES = {
    ABERRATION: 'PURPLE',
    BEAST: 'GREEN',
    CELESTIAL: 'SKY',
    CONSTRUCT: 'IRON',
    DRAGON: 'RED',
    ELEMENTAL: 'ORANGE',
    FEY: 'TEAL',
    FIEND: 'RED',
    GIANT: 'BROWN',
    HUMANOID: 'BLUE',
    MONSTROSITY: 'WINE',
    OOZE: 'OLIVE',
    PLANT: 'MOSS',
    UNDEAD: 'BLACK',
};
const DRAGONS = {
    Black: 'BLACK',
    Blue: 'BLUE',
    Brass: 'BRASS',
    Bronze: 'BROWN',
    Copper: 'COPPER',
    Gold: 'GOLD',
    Green: 'GREEN',
    Red: 'RED',
    Silver: 'SILVER',
    White: 'WHITE',
};

const byMonster = new Map(
    Object.entries(DRAWINGS).flatMap(([drawing, monsters]) =>
        monsters.map((monster) => [monster, drawing]),
    ),
);

/**
 * @param {string} english the name of the monster in English
 * @param {string} type
 */
export function emblemOf(english, type) {
    const drawing = byMonster.get(english);
    if (!drawing) {
        throw new Error(`Nobody has chosen a drawing for ${english}`);
    }
    const [, dragon] = /\b(\w+) Dragon\b/.exec(english) ?? [];
    return { drawing, enamel: DRAGONS[dragon] ?? TYPES[type] };
}
