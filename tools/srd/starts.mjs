/**
 * How each class begins. The scores and what each one is like come from the tables of the chapter about creating a
 * character, and the equipment is what the table of each class says in words. Each thing is its id, how many there are,
 * and its name when it is one in particular.
 */
const ARROWS = [
    ['ammunition', 20, 'Flechas'],
    ['quiver', 1],
];
const kit = (gold, ...things) => ({
    gold,
    things: things.map(([thing, count = 1, name = '']) => ({
        thing,
        count,
        ...(name && { name }),
    })),
});

export const CLASSES = {
    barbarian: {
        likes: 'Batalla',
        complexity: 'Media',
        scores: [15, 13, 14, 10, 12, 8],
        emblem: ['battle-axe', 'RED'],
        kits: [kit(15, ['greataxe'], ['handaxe', 4], ['explorers-pack']), kit(75)],
        multiclass: { weapons: ['MARTIAL'], armor: ['SHIELD'] },
    },
    bard: {
        likes: 'Actuación',
        complexity: 'Alta',
        scores: [8, 14, 12, 13, 10, 15],
        emblem: ['lyre', 'WINE'],
        kits: [
            kit(
                19,
                ['leather-armor'],
                ['dagger', 2],
                ['musical-instrument'],
                ['entertainers-pack'],
            ),
            kit(90),
        ],
        multiclass: { skills: 1, armor: ['LIGHT'], tools: 'Un instrumento musical' },
        cantrips: ['dancing-lights', 'vicious-mockery'],
        spells: ['charm-person', 'color-spray', 'dissonant-whispers', 'healing-word'],
    },
    warlock: {
        likes: 'Ocultismo',
        complexity: 'Alta',
        scores: [8, 14, 13, 12, 10, 15],
        emblem: ['warlock-eye', 'PURPLE'],
        kits: [
            kit(
                15,
                ['leather-armor'],
                ['sickle'],
                ['dagger', 2],
                ['arcane-focus', 1, 'Orbe (canalizador arcano)'],
                ['book', 1, 'Libro de conocimiento oculto'],
                ['scholars-pack'],
            ),
            kit(100),
        ],
        multiclass: { armor: ['LIGHT'] },
        cantrips: ['eldritch-blast', 'prestidigitation'],
        spells: ['charm-person', 'hex'],
    },
    cleric: {
        likes: 'Dioses',
        complexity: 'Media',
        scores: [14, 8, 13, 10, 15, 12],
        emblem: ['holy-symbol', 'BRASS'],
        kits: [
            kit(7, ['chain-shirt'], ['shield'], ['mace'], ['priests-pack'], ['holy-symbol']),
            kit(110),
        ],
        multiclass: { armor: ['LIGHT', 'MEDIUM', 'SHIELD'] },
        cantrips: ['guidance', 'sacred-flame', 'thaumaturgy'],
        spells: ['bless', 'cure-wounds', 'guiding-bolt', 'shield-of-faith'],
    },
    druid: {
        likes: 'Naturaleza',
        complexity: 'Alta',
        scores: [8, 12, 14, 13, 15, 10],
        emblem: ['oak-leaf', 'GREEN'],
        kits: [
            kit(
                9,
                ['leather-armor'],
                ['shield'],
                ['sickle'],
                ['quarterstaff', 1, 'Bastón (canalizador druídico)'],
                ['explorers-pack'],
                ['herbalism-kit'],
            ),
            kit(50),
        ],
        multiclass: { armor: ['LIGHT', 'SHIELD'] },
        cantrips: ['druidcraft', 'produce-flame'],
        spells: ['animal-friendship', 'cure-wounds', 'faerie-fire', 'thunderwave'],
    },
    ranger: {
        likes: 'Supervivencia',
        complexity: 'Media',
        scores: [12, 15, 13, 8, 14, 10],
        emblem: ['pocket-bow', 'MOSS'],
        kits: [
            kit(
                7,
                ['studded-leather-armor'],
                ['longbow'],
                ['scimitar'],
                ['shortsword'],
                ...ARROWS,
                ['druidic-focus', 1, 'Rama de muérdago (canalizador druídico)'],
                ['explorers-pack'],
            ),
            kit(150),
        ],
        multiclass: { skills: 1, weapons: ['MARTIAL'], armor: ['LIGHT', 'MEDIUM', 'SHIELD'] },
        spells: ['cure-wounds', 'ensnaring-strike'],
    },
    fighter: {
        likes: 'Armas',
        complexity: 'Baja',
        scores: [15, 14, 13, 8, 10, 12],
        emblem: ['crossed-swords', 'BLUE'],
        kits: [
            kit(4, ['chain-mail'], ['greatsword'], ['flail'], ['javelin', 8], ['dungeoneers-pack']),
            kit(
                11,
                ['studded-leather-armor'],
                ['longbow'],
                ['scimitar'],
                ['shortsword'],
                ...ARROWS,
                ['dungeoneers-pack'],
            ),
            kit(155),
        ],
        multiclass: { weapons: ['MARTIAL'], armor: ['LIGHT', 'MEDIUM', 'SHIELD'] },
    },
    sorcerer: {
        likes: 'Poderes',
        complexity: 'Alta',
        scores: [10, 13, 14, 8, 12, 15],
        emblem: ['dragon-spiral', 'ORANGE'],
        kits: [
            kit(
                28,
                ['spear'],
                ['dagger', 2],
                ['arcane-focus', 1, 'Cristal (canalizador arcano)'],
                ['dungeoneers-pack'],
            ),
            kit(50),
        ],
        multiclass: {},
        cantrips: ['light', 'prestidigitation', 'shocking-grasp', 'sorcerous-burst'],
        spells: ['burning-hands', 'detect-magic'],
    },
    wizard: {
        likes: 'Libros de conjuros',
        complexity: 'Media',
        scores: [8, 12, 13, 15, 14, 10],
        emblem: ['spell-book', 'SKY'],
        kits: [
            kit(
                5,
                ['quarterstaff', 1, 'Bastón (canalizador arcano)'],
                ['dagger', 2],
                ['robe'],
                ['book', 1, 'Libro de conjuros'],
                ['scholars-pack'],
            ),
            kit(55),
        ],
        multiclass: {},
        cantrips: ['light', 'mage-hand', 'ray-of-frost'],
        spells: [
            'detect-magic',
            'feather-fall',
            'mage-armor',
            'magic-missile',
            'sleep',
            'thunderwave',
        ],
    },
    monk: {
        likes: 'Combate sin armas',
        complexity: 'Alta',
        scores: [12, 15, 13, 10, 14, 8],
        emblem: ['fist', 'TEAL'],
        kits: [kit(11, ['spear'], ['dagger', 5], ['explorers-pack']), kit(50)],
        multiclass: {},
    },
    paladin: {
        likes: 'Defensa',
        complexity: 'Media',
        scores: [15, 10, 13, 8, 12, 14],
        emblem: ['winged-sword', 'GOLD'],
        kits: [
            kit(
                9,
                ['chain-mail'],
                ['shield'],
                ['longsword'],
                ['javelin', 6],
                ['holy-symbol'],
                ['priests-pack'],
            ),
            kit(150),
        ],
        multiclass: { weapons: ['MARTIAL'], armor: ['LIGHT', 'MEDIUM', 'SHIELD'] },
        spells: ['heroism', 'searing-smite'],
    },
    rogue: {
        likes: 'Sigilo',
        complexity: 'Baja',
        scores: [12, 15, 13, 14, 10, 8],
        emblem: ['cloak-dagger', 'BLACK'],
        kits: [
            kit(
                8,
                ['leather-armor'],
                ['shortsword'],
                ['dagger', 2],
                ['shortbow'],
                ...ARROWS,
                ['thieves-tools'],
                ['burglars-pack'],
            ),
            kit(100),
        ],
        multiclass: { skills: 1, armor: ['LIGHT'], tools: 'Herramientas de ladrón' },
    },
};

export const SPECIES = {
    dragonborn: ['dragon-head', 'RED'],
    elf: ['woman-elf-face', 'TEAL'],
    dwarf: ['dwarf-face', 'BROWN'],
    gnome: ['bad-gnome', 'PURPLE'],
    goliath: ['giant', 'IRON'],
    human: ['person', 'BLUE'],
    halfling: ['barefoot', 'MOSS'],
    orc: ['orc-head', 'GREEN'],
    tiefling: ['horned-skull', 'WINE'],
};

export const BACKGROUNDS = {
    acolyte: {
        emblem: ['prayer', 'BRASS'],
        kits: [
            kit(
                8,
                ['calligraphers-supplies'],
                ['book', 1, 'Libro de oraciones'],
                ['holy-symbol'],
                ['parchment', 10],
                ['robe'],
            ),
            kit(50),
        ],
    },
    criminal: {
        emblem: ['robber-mask', 'BLACK'],
        kits: [
            kit(
                16,
                ['dagger', 2],
                ['thieves-tools'],
                ['crowbar'],
                ['pouch', 2],
                ['clothes-travelers'],
            ),
            kit(50),
        ],
    },
    sage: {
        emblem: ['quill-ink', 'SKY'],
        kits: [
            kit(
                8,
                ['quarterstaff'],
                ['calligraphers-supplies'],
                ['book', 1, 'Libro de historia'],
                ['parchment', 8],
                ['robe'],
            ),
            kit(50),
        ],
    },
    soldier: {
        emblem: ['swords-emblem', 'RED'],
        kits: [
            kit(
                14,
                ['spear'],
                ['shortbow'],
                ...ARROWS,
                ['gaming-set'],
                ['healers-kit'],
                ['clothes-travelers'],
            ),
            kit(50),
        ],
    },
};

/** On its medal, a feat has what all the ones of its kind have. */
export const FEATS = {
    ORIGIN: ['footprint', 'GREEN'],
    GENERAL: ['muscle-up', 'BLUE'],
    FIGHTING_STYLE: ['sword-array', 'RED'],
    EPIC_BOON: ['laurel-crown', 'PURPLE'],
};
