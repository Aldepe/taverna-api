import { ABILITIES } from './words.mjs';

const TYPES = [
    'ácido',
    'contundente',
    'cortante',
    'frío',
    'fuego',
    'fuerza',
    'necrótico',
    'perforante',
    'psíquico',
    'radiante',
    'relámpago',
    'trueno',
    'veneno',
];
const TYPE = `(?:de )?(${TYPES.join('|')})`;
const DICE = String.raw`(\d+d\d+(?: \+ \d+)?)`;
const WITH_ABILITY = String.raw`( más tu modificador por aptitud mágica)?`;
/** Each way of saying what happens, and where its parts are. */
const WAYS = [
    [
        new RegExp(`${DICE} (?:puntos )?(?:de )?daño ${TYPE}`, 'g'),
        'DAMAGE',
        ([, dice, type]) => ({ dice, type }),
    ],
    [
        new RegExp(`daño ${TYPE} igual a ${DICE}${WITH_ABILITY}`, 'g'),
        'DAMAGE',
        ([, type, dice, ability]) => ({ dice, type, ability }),
    ],
    [
        new RegExp(`puntos de golpe igual a ${DICE}${WITH_ABILITY}`, 'g'),
        'HEAL',
        ([, dice, ability]) => ({ dice, ability }),
    ],
    [new RegExp(`recuperan? ${DICE} puntos de golpe`, 'g'), 'HEAL', ([, dice]) => ({ dice })],
    [new RegExp(`${DICE} puntos de golpe temporales`, 'g'), 'TEMPORARY', ([, dice]) => ({ dice })],
    // The type is something to choose, or depends on something else.
    [new RegExp(`${DICE} (?:puntos )?de daño`, 'g'), 'DAMAGE', ([, dice]) => ({ dice })],
];
const LATER = /\*\*(?:Con un espacio de conjuro de nivel superior|Mejora de truco)\.\*\* /;
const HIGHER = new RegExp(
    `(?:daño|curación)(?: ${TYPE})?[^.]*? aumenta(?:n)? en ${DICE} por cada (dos niveles|nivel)`,
);

/** The ones that say it in a way of their own, or whose first dice are not the ones that matter. */
const APART = {
    'Mano arcana': {
        attack: 'MELEE',
        rolls: [{ dice: '5d8', as: 'DAMAGE', type: 'fuerza', higher: '2d8', every: 1 }],
    },
    'Bola de fuego de explosión retardada': {
        save: 'DEXTERITY',
        half: true,
        rolls: [{ dice: '12d6', as: 'DAMAGE', type: 'fuego', higher: '1d6', every: 1 }],
    },
    'Muro de hielo': {
        save: 'DEXTERITY',
        half: true,
        rolls: [{ dice: '10d6', as: 'DAMAGE', type: 'frío', higher: '2d6', every: 1 }],
    },
    // What it rolls is only for when it goes wrong.
    Teletransporte: {},
};

/**
 * What can be rolled for a spell: its attack, the saving throw against it, and its first dice, with what they add when it
 * is cast with a better slot. A cantrip has once more the same dice from the levels 5, 11 and 17.
 *
 * @param {string} name
 * @param {string} text
 * @param {number} level
 */
export function deedOf(name, text, level) {
    if (APART[name]) {
        return Object.keys(APART[name]).length ? { deed: APART[name] } : {};
    }
    const [now, later = ''] = text.split(LATER);
    const attack = /ataque de conjuro (a distancia|cuerpo a cuerpo)/.exec(now)?.[1];
    const save = /tirada de salvación de (\p{Lu}\p{L}+)/u.exec(now)?.[1];
    const rolls = rollsIn(now);
    const [, type, dice, every] = HIGHER.exec(later) ?? [];
    const grows = rolls.find((roll) => !type || roll.type === type);
    if (dice && grows) {
        grows.higher = dice;
        grows.every = every === 'nivel' ? 1 : 2;
    }
    const isStronger = level === 0 && /aumenta en \d+d\d+ cuando alcanzas/.test(later);
    if (!attack && !save && !rolls.length) {
        return {};
    }
    return {
        deed: {
            ...(attack && { attack: attack === 'a distancia' ? 'RANGED' : 'MELEE' }),
            ...(ABILITIES[save] && { save: ABILITIES[save] }),
            ...(/la mitad del? daño/.test(now) && save && { half: true }),
            ...(rolls.length && { rolls }),
            ...(isStronger && { cantrip: true }),
        },
    };
}

/** The ones of the first sentence that has any. The ones that come later are for the next turns, or for special cases. */
function rollsIn(text) {
    for (const sentence of text.split(/(?<=[.;:])\s+|\n+/)) {
        const taken = [];
        const rolls = [];
        for (const [way, as, read] of WAYS) {
            for (const found of sentence.matchAll(way)) {
                const [start, end] = [found.index, found.index + found[0].length];
                if (taken.some(([from, to]) => start < to && end > from)) {
                    continue;
                }
                taken.push([start, end]);
                const { dice, type, ability } = read(found);
                rolls.push({
                    start,
                    dice,
                    as,
                    ...(type && { type }),
                    ...(ability && { ability: true }),
                });
            }
        }
        if (rolls.length) {
            return rolls
                .sort((one, other) => one.start - other.start)
                .map(({ start: _, ...roll }) => roll);
        }
    }
    return [];
}
