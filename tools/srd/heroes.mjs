import fs from 'node:fs';
import { CHANGES, OF_FEATS, OF_OPTIONS } from './changes.mjs';
import { readClasses } from './classes.mjs';
import { slug } from './names.mjs';
import { readFeats, readOrigins } from './origins.mjs';
import * as starts from './starts.mjs';

const NAMES = JSON.parse(fs.readFileSync(new URL('names.json', import.meta.url), 'utf8'));
/** The spells by how the tables of the document write them, which is without a capital letter except the first one. */
const SPELLS = new Map(
    Object.entries(NAMES.spells).map(([name, [english]]) => [name.toLowerCase(), slug(english)]),
);
const THINGS = new Set(Object.values(NAMES.equipment).map(([english]) => slug(english)));

const WEAPONS = [
    [/sencillas/, 'SIMPLE'],
    [/y marciales$/, 'MARTIAL'],
    [/la propiedad “ligera”/, 'LIGHT_MARTIAL'],
    [/las propiedades “ligera” o “sutil”/, 'LIGHT_OR_FINESSE_MARTIAL'],
];
const ARMOR = [
    [/ligeras/, 'LIGHT'],
    [/medias/, 'MEDIUM'],
    [/pesadas/, 'HEAVY'],
    [/escudos/, 'SHIELD'],
];
const CASTERS = {
    bard: ['FULL', 'CHARISMA'],
    warlock: ['PACT', 'CHARISMA'],
    cleric: ['FULL', 'WISDOM'],
    druid: ['FULL', 'WISDOM'],
    ranger: ['HALF', 'WISDOM'],
    sorcerer: ['FULL', 'CHARISMA'],
    wizard: ['FULL', 'INTELLIGENCE', { first: 6, eachLevel: 2 }],
    paladin: ['HALF', 'CHARISMA'],
};
const wordsOf = (text, words) => words.filter(([word]) => word.test(text)).map(([, key]) => key);
const emblemOf = ([drawing, enamel]) => ({ drawing, enamel });

/** Everything that a character is made of: the text of the document, and what each part of it changes. */
export async function readHeroes(file) {
    const { classes, subclasses } = await readClasses(file);
    const { species, backgrounds } = await readOrigins(file);
    const feats = await readFeats(file);
    const everything = {
        classes: classes.map((it) => toClass(it, subclasses.find((each) => each.class === it.id))),
        subclasses: subclasses.map((it) => ({ ...it, features: withChanges(it.id, it.features) })),
        species: species.map((it) => ({
            ...it,
            emblem: emblemOf(starts.SPECIES[it.id]),
            features: withChanges(it.id, it.features),
        })),
        backgrounds: backgrounds.map(({ equipment, ...it }) => {
            const { emblem, kits } = starts.BACKGROUNDS[it.id];
            return { ...it, emblem: emblemOf(emblem), equipment, kits };
        }),
        feats: feats.map((it) => ({
            ...it,
            emblem: emblemOf(starts.FEATS[it.category]),
            ...complete(OF_FEATS[it.id] ?? {}, it.text),
        })),
    };
    check(everything);
    return everything;
}

/** All the subclasses of a class begin and go on at the same levels, so the one of the document says which ones. */
function toClass({ options, levels, columns, casting, weapons, armor, multiclass, ...it }, subclass) {
    const {
        emblem,
        scores,
        likes,
        complexity,
        kits,
        multiclass: later,
        cantrips,
        spells,
    } = starts.CLASSES[it.id];
    const [caster, ability, book] = CASTERS[it.id] ?? [];
    const all = options.map((each) => ({
        ...each,
        ...complete(OF_OPTIONS[each.key] ?? {}, each.text),
    }));
    const features = withChanges(it.id, it.features, all);
    const isSubclass = ({ name }) => name.startsWith('Subclase de ');
    return {
        ...it,
        emblem: emblemOf(emblem),
        likes,
        complexity,
        scores,
        weapons: wordsOf(weapons, WEAPONS),
        armor: wordsOf(armor, ARMOR),
        kits,
        multiclass: { weapons: [], armor: [], skills: 0, tools: '', ...later, text: multiclass },
        columns: Object.fromEntries(
            Object.entries(columns).map(([key, values]) => [key, values.map(String)]),
        ),
        ...(casting && {
            casting: {
                kind: caster,
                ability,
                list: it.id.toUpperCase(),
                ...casting,
                suggested: [...(cantrips ?? []), ...spells],
                ...(book && { book }),
            },
        }),
        subclassLevels: [...new Set(subclass.features.map(({ level }) => level))],
        features: features.filter((feature) => !isSubclass(feature)),
    };
}

function withChanges(owner, features, options) {
    const changes = CHANGES[owner] ?? {};
    for (const key of Object.keys(changes)) {
        if (!features.some((feature) => feature.key === key)) {
            throw new Error(`${owner} does not have any feature called ${key}`);
        }
    }
    return features.map((feature) => {
        const own = complete(changes[feature.key] ?? {}, feature.text, options);
        const spells = spellsIn(feature);
        return {
            ...feature,
            ...own,
            ...(spells.length && { changes: [...(own.changes ?? []), ...spells] }),
        };
    });
}

/** A table with the spells that a subclass always has prepared, by the level where each of them comes. */
function spellsIn({ name, text, key }) {
    if (!name.startsWith('Conjuros ') || key === 'conjuros-del-circulo-de-la-tierra') {
        return [];
    }
    return [...text.matchAll(/^\| (\d+) \| (.*) \|$/gm)].flatMap(([, level, names]) =>
        [...names.matchAll(/\*([^*]+)\*/g)].flatMap(([, list]) =>
            list.split(', ').map((each) => {
                const spell = SPELLS.get(each.toLowerCase());
                if (!spell) {
                    throw new Error(`There is no spell called ${each}`);
                }
                return { kind: 'SPELL', spell, level: Number(level) };
            }),
        ),
    );
}

/** Each choice with its key, and each option with what the text says about it. */
function complete({ changes = [], choices = [] }, text, ofTheClass) {
    return {
        ...(changes.length && { changes }),
        ...(choices.length && {
            choices: choices.map(({ key = 'eleccion', options, ...choice }) => ({
                key,
                ...choice,
                ...(options && {
                    options:
                        options === 'CLASS'
                            ? ofTheClass
                            : options.map((option) => toOption(option, text)),
                }),
            })),
        }),
    };
}

function toOption({ name, changes, choices }, text) {
    return {
        key: slug(name),
        name,
        text: aboutIt(name, text),
        ...complete({ changes, choices }, ''),
    };
}

/** What it says behind the name of an option: in its paragraph, in its point of a list or in its row of a table. */
function aboutIt(name, text) {
    const paragraph = text
        .split(/\n+/)
        .map((line) => line.replace(/^- /, ''))
        .find((line) => line.startsWith(`**${name}.** `) || line.startsWith(`**${name} (`));
    if (paragraph) {
        return paragraph.replace(/^\*\*[^*]+\*\* /, '');
    }
    const [, table] = text.split(`**Terreno ${name.toLowerCase()}**`);
    if (table) {
        const [rows] = table.trim().split('\n\n');
        return [...rows.matchAll(/^\| (\d+) \| (.*) \|$/gm)]
            .map(([, level, spells]) => `En el nivel ${level}, ${spells}.`)
            .join(' ');
    }
    const row = text.split('\n').find((line) => line.startsWith(`| ${name} | `));
    if (!row) {
        return '';
    }
    const [, ...cells] = row
        .split('|')
        .map((cell) => cell.trim())
        .filter(Boolean);
    const [now, third, fifth] = cells;
    return fifth ? `${now} En el nivel 3, ${third}, y en el 5, ${fifth}.` : now;
}

/** Everything that is named has to be somewhere. */
function check(everything) {
    const spells = new Set(SPELLS.values());
    const look = (value) => {
        if (Array.isArray(value)) {
            value.forEach(look);
        } else if (value && typeof value === 'object') {
            if (value.kind === 'SPELL' && !spells.has(value.spell)) {
                throw new Error(`There is no spell ${value.spell}`);
            }
            if (value.thing && !THINGS.has(value.thing)) {
                throw new Error(`There is no ${value.thing} to begin with`);
            }
            value.suggested?.forEach((spell) => {
                if (!spells.has(spell)) {
                    throw new Error(`There is no spell ${spell} to suggest`);
                }
            });
            Object.values(value).forEach(look);
        }
    };
    look(everything);
}
