import { readLines } from './lines.mjs';
import { slug } from './names.mjs';
import { joined, prose, tidy } from './text.mjs';

/**
 * What the document of 2014 has and nobody has published again. Everything else is in the new one, sometimes with another
 * name: the thug is a tough, and the veteran is a warrior.
 */
const MONSTERS = {
    Duergar: { page: 332, english: 'Duergar', emblem: ['dwarf-king', 'IRON'] },
    'Elfo, drow': {
        page: 335,
        name: 'Elfo oscuro (drow)',
        english: 'Drow',
        covers: ['drow'],
        emblem: ['woman-elf-face', 'PURPLE'],
    },
    'Gnomo de las profundidades (svirfneblin)': {
        page: 345,
        english: 'Deep Gnome (Svirfneblin)',
        emblem: ['bad-gnome', 'IRON'],
    },
    'Hombre lagarto': { page: 353, english: 'Lizardfolk', emblem: ['lizardman', 'GREEN'] },
    Orco: { page: 372, english: 'Orc', emblem: ['orc-head', 'GREEN'] },
    'Semidragón rojo veterano': {
        page: 380,
        english: 'Half-Red Dragon Veteran',
        emblem: ['dragon-head', 'RED'],
    },
};
const TYPES = { Humanoide: 'HUMANOID' };
const SIZES = { Pequeño: 'SMALL', Mediano: 'MEDIUM' };
const ABILITIES = ['strength', 'dexterity', 'constitution', 'intelligence', 'wisdom', 'charisma'];
const DETAILS = {
    Habilidades: 'skills',
    'Resistencia a daño': 'resistances',
    Sentidos: 'senses',
    Idiomas: 'languages',
};
const SECTIONS = { Acciones: 'actions', Reacciones: 'reactions' };

const isBold = ({ runs }) => runs[0].bold && !runs[0].italic;
const isName = (line) => line.size > 11.5 && isBold(line);
const isSection = (line) => line.size > 10.5 && line.size < 11.5 && isBold(line);
const isTrait = ({ runs }) => runs[0].bold && runs[0].italic;
/** The licence at the foot of the page, and its number. */
const isText = ({ size, text }) => size > 9 && !/^Documento de referencia del sistema/.test(text);

/** @param {string} file */
export async function readLeftOut(file) {
    const monsters = [];
    for (const [title, more] of Object.entries(MONSTERS)) {
        const lines = (await readLines(file, more.page, more.page + 1)).filter(isText);
        const start = lines.findIndex((line) => isName(line) && line.text === title);
        const end = lines.findIndex((line, i) => i > start && line.size > 11.5);
        monsters.push(toMonster({ name: title, ...more }, lines.slice(start + 1, end)));
    }
    return { monsters, species: await readSpecies(file) };
}

function toMonster({ name, page, english, covers = [], emblem }, lines) {
    const first = lines.findIndex((line) => isTrait(line) || isSection(line));
    const facts = lines.slice(0, first);
    const fields = fieldsOf(facts);
    const scores = [
        ...facts
            .map(({ text }) => text)
            .join(' ')
            .matchAll(/(\d+) \(([+−]\d+)\)/g),
    ];
    const [, kind, size, tags = '', alignment] = /^(\p{L}+) (\p{L}+)(?: \(([^)]+)\))?, (.+)$/u.exec(
        facts[0].text,
    );
    const [, armor, gear = ''] = /^(\d+)(?: \((.*)\))?$/.exec(fields['Clase de Armadura']);
    const [, hitPoints, hitDice] = /^(\d+) \(([^)]+)\)$/.exec(fields['Puntos de golpe']);
    const [, challenge, experience] = /^([\d/]+) \(([\d ]+) PX\)$/.exec(fields['Desafío']);
    const abilities = Object.fromEntries(
        ABILITIES.map((ability, i) => [
            ability,
            { score: Number(scores[i][1]), save: Number(scores[i][2].replace('−', '-')) },
        ]),
    );
    return {
        id: slug(english),
        name,
        english,
        covers,
        page,
        emblem: { drawing: emblem[0], enamel: emblem[1] },
        type: TYPES[kind],
        sizes: [SIZES[size]],
        tags,
        alignment,
        armorClass: Number(armor),
        initiative: abilities.dexterity.save,
        hitPoints: Number(hitPoints),
        hitDice: hitDice.replace('−', '-'),
        speed: fields.Velocidad,
        abilities,
        details: {
            ...Object.fromEntries(
                Object.entries(DETAILS).flatMap(([label, key]) =>
                    fields[label] ? [[key, fields[label]]] : [],
                ),
            ),
            ...(/natural/.test(gear) ? {} : { gear }),
        },
        challenge,
        experience: Number(experience.replace(/\s/g, '')),
        // It grows every four levels of challenge.
        proficiency: Number(challenge) > 4 ? 3 : 2,
        ...sectionsOf(lines.slice(first)),
    };
}

/** Everything that is "label: value", although it goes on in the next line. */
function fieldsOf(lines) {
    const fields = {};
    let label;
    for (const { runs } of lines) {
        runs.forEach(({ text, bold }, i) => {
            if (bold && text.trim().endsWith(':')) {
                label = text.trim().slice(0, -1);
                fields[label] = '';
            } else if (label && !bold && !/^\d+ \([+−]/.test(text.trim())) {
                fields[label] = i ? fields[label] + text : joined(fields[label], text);
            }
        });
    }
    // As in the new document, the passive perception is not one more sense.
    fields.Sentidos = fields.Sentidos.replace(', Percepción', '; Percepción');
    return Object.fromEntries(Object.entries(fields).map(([key, value]) => [key, tidy(value)]));
}

function sectionsOf(lines) {
    const sections = {};
    let section = 'traits';
    for (const line of lines) {
        if (isSection(line)) {
            section = SECTIONS[line.text];
        } else if (isTrait(line) && !isUnfinished(sections[section]?.at(-1))) {
            (sections[section] ??= []).push([line]);
        } else {
            sections[section].at(-1).push(line);
        }
    }
    return Object.fromEntries(
        Object.entries(sections).map(([key, traits]) => [key, traits.map(toFeature)]),
    );
}

/** A long name goes on in the next line, until its full stop. */
const isUnfinished = (trait) =>
    trait?.every(({ runs }) => runs.every(({ bold, italic }) => bold && italic)) &&
    !/\.$/.test(trait.at(-1).text);

function toFeature(lines) {
    const { name, text } = titled(lines);
    const [, only, note = ''] = /^(.*?)(?: \(([^)]*)\))?$/.exec(name);
    const again = /^recarga (\d)/.exec(note);
    const uses = again
        ? { per: 'RECHARGE', times: 1, from: Number(again[1]) }
        : /^se recarga tras un descanso/.test(note)
          ? { per: 'REST', times: 1 }
          : undefined;
    return { name: only, ...(uses && { uses }), text: asAList(text) };
}

/** The name of a trait goes in front of its text, with other letters. Everything is only one paragraph. */
function titled(lines) {
    const isTitle = ({ bold, italic }) => bold && italic;
    const name = lines.flatMap(({ runs }) => runs.filter(isTitle).map(({ text }) => text.trim()));
    const rest = lines
        .map((line) => ({ ...line, runs: line.runs.filter((run) => !isTitle(run)) }))
        .filter(({ runs }) => runs.length);
    return {
        name: small(tidy(name.join(' '))).replace(/\.$/, ''),
        text: prose(rest)
            .replaceAll('\n\n', ' ')
            .replace(/ Impacto:/, ' *Impacto:*'),
    };
}

/** "Sensibilidad a la Luz Solar" is "Sensibilidad a la luz solar", as in the new document. */
const small = (name) =>
    name.replace(/(?<=\S.*)\p{Lu}(?=\p{Ll})/gu, (letter) => letter.toLowerCase());

/** The spells of a monster, as the new document writes them: each line is a point of a list. */
function asAList(text) {
    const [intro, ...lines] = text.split(/ ?(?=(?:A voluntad|\d\/día cada uno): )/);
    return [intro.trim(), ...lines.map(toPoint)].join('\n').replace(':\n-', ':\n\n-');
}

function toPoint(line) {
    const [, when, spells] = /^(.*?): (.*)$/.exec(line.replaceAll('*', ''));
    const names = spells.split(/\s*,\s*/).map((spell) => {
        const [, name, note = ''] = /^(.*?)( \(.*\))?$/.exec(spell.trim());
        return `*${name}*${note}`;
    });
    return `- **${when}:** ${names.join(', ')}`;
}

const SPECIES_PAGES = [6, 7];
const SPECIES = {
    Semielfo: {
        english: 'Half-Elf',
        emblem: ['woman-elf-face', 'BROWN'],
        size: 'Mediano (entre 1,5 y 1,8 m de altura)',
        raises: [['CHARISMA', 2]],
        others: 2,
        changes: {
            'vision-en-la-oscuridad': {
                changes: [{ kind: 'SENSE', sense: 'DARKVISION', metres: 18 }],
            },
            'versatil-con-habilidades': {
                choices: [{ key: 'eleccion', of: 'SKILL', amount: { fixed: 2 } }],
            },
        },
    },
    Semiorco: {
        english: 'Half-Orc',
        emblem: ['orc-head', 'MOSS'],
        size: 'Mediano (de 1,5 m a más de 1,8 m de altura)',
        raises: [
            ['STRENGTH', 2],
            ['CONSTITUTION', 1],
        ],
        others: 0,
        changes: {
            'vision-en-la-oscuridad': {
                changes: [{ kind: 'SENSE', sense: 'DARKVISION', metres: 18 }],
            },
            amenazador: {
                changes: [
                    {
                        kind: 'PROFICIENCY',
                        field: 'SKILL',
                        which: ['INTIMIDATION'],
                        grade: 'PROFICIENT',
                    },
                ],
            },
            'aguante-incansable': {
                changes: [
                    {
                        kind: 'USES',
                        name: 'Aguante incansable',
                        amount: { fixed: 1 },
                        comeback: 'LONG',
                    },
                ],
            },
        },
    },
};
/** What is not a trait in the new rules, or what everybody already has there. */
const NOT_A_TRAIT = ['alineamiento', 'edad', 'tamano', 'velocidad', 'idiomas'];

async function readSpecies(file) {
    const lines = (await readLines(file, ...SPECIES_PAGES)).filter(isText);
    const isSpecies = ({ size }) => size > 17;
    return Object.entries(SPECIES).map(([name, more]) => {
        const start = lines.findIndex((line) => isSpecies(line) && line.text === name);
        const end = lines.findIndex((line, i) => i > start && isSpecies(line));
        const traits = [];
        for (const line of lines.slice(start + 1, end)) {
            if (isTrait(line)) {
                traits.push([line]);
            } else {
                traits.at(-1)?.push(line);
            }
        }
        const features = traits
            .map(titled)
            .map(({ name: trait, text }) => ({ key: slug(trait), name: trait, level: 1, text }))
            .filter(({ key }) => !NOT_A_TRAIT.includes(key))
            .map((feature) => ({
                ...feature,
                ...(feature.key === 'mejora-de-caracteristica'
                    ? ofTheOldRules(more)
                    : more.changes[feature.key]),
            }));
        for (const key of Object.keys(more.changes)) {
            if (!features.some((feature) => feature.key === key)) {
                throw new Error(`${name} does not have any trait called ${key}`);
            }
        }
        return {
            id: slug(more.english),
            name,
            english: more.english,
            page: lines[start].page,
            emblem: { drawing: more.emblem[0], enamel: more.emblem[1] },
            creatureType: 'humanoide',
            size: more.size,
            sizes: ['MEDIUM'],
            speed: 9,
            features,
        };
    });
}

/** In 2014 the species raised the scores, and in 2024 it is the background. Both at once would be too much. */
const ofTheOldRules = ({ raises, others }) => ({
    choices: [
        {
            key: 'eleccion',
            of: 'OPTION',
            amount: { fixed: 1 },
            options: [
                {
                    key: 'con-el-trasfondo',
                    name: 'Como en las reglas de 2024',
                    text: 'Las puntuaciones ya las aumenta tu trasfondo, así que la especie no suma nada.',
                },
                {
                    key: 'con-la-especie',
                    name: 'Como en las reglas de 2014',
                    text: 'La especie suma lo que dice este atributo. Es para quien no lo suma con su trasfondo.',
                    changes: raises.map(([ability, points]) => ({
                        kind: 'RAISE',
                        ability,
                        amount: { fixed: points },
                        most: 20,
                    })),
                    ...(others && {
                        choices: [
                            { key: 'otras', of: 'INCREASE', amount: { fixed: others }, most: 20 },
                        ],
                    }),
                },
            ],
        },
    ],
});
