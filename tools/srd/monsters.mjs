import { CORRECTIONS } from './corrections.mjs';
import { blocksOf } from './blocks.mjs';
import { emblemOf } from './emblems.mjs';
import { readLines } from './lines.mjs';
import { known } from './names.mjs';
import { joined, plain, prose, tidy } from './text.mjs';

const PAGES = [283, 398];
/** The only one that is not with the others: a magic item turns into it. */
const STRAY = { page: 256, name: 'Mosca gigante' };

const SECTIONS = {
    Atributos: 'traits',
    Acciones: 'actions',
    'Acciones adicionales': 'bonusActions',
    Reacciones: 'reactions',
    'Acciones legendarias': 'legendaryActions',
};
const TYPES = {
    Aberración: 'ABERRATION',
    Autómata: 'CONSTRUCT',
    Bestia: 'BEAST',
    Celestial: 'CELESTIAL',
    Cieno: 'OOZE',
    Dragón: 'DRAGON',
    Elemental: 'ELEMENTAL',
    Feérico: 'FEY',
    Gigante: 'GIANT',
    Humanoide: 'HUMANOID',
    Infernal: 'FIEND',
    Monstruosidad: 'MONSTROSITY',
    'Muerto viviente': 'UNDEAD',
    Planta: 'PLANT',
};
const SIZES = {
    Diminut: 'TINY',
    Pequeñ: 'SMALL',
    Median: 'MEDIUM',
    Grande: 'LARGE',
    Enorme: 'HUGE',
    Gargantuesc: 'GARGANTUAN',
};
const ABILITIES = {
    Fue: 'strength',
    Des: 'dexterity',
    Con: 'constitution',
    Int: 'intelligence',
    Sab: 'wisdom',
    Car: 'charisma',
};
const DETAILS = {
    Habilidades: 'skills',
    Vulnerabilidades: 'vulnerabilities',
    Resistencias: 'resistances',
    Inmunidades: 'immunities',
    Equipo: 'gear',
    Sentidos: 'senses',
    Idiomas: 'languages',
};

/** The size of the letters says what each line is. */
const isGroup = ({ size }) => size > 17;
const isName = ({ size, runs }) => size > 14 && size < 17 && runs[0].bold;
const isSection = ({ size, text }) => size > 11.5 && size < 13 && text in SECTIONS;
const isTrait = ({ runs }) => runs[0].bold && runs[0].italic;
const isScores = ({ text }) => /^(Fue|Int) \d/.test(text);

/** Every monster of the document, as it is written. */
export async function readMonsters(file) {
    const lines = await readLines(file, ...PAGES);
    const pageOfTheStray = await readLines(file, STRAY.page, STRAY.page);
    const [stray] = blocksOf(pageOfTheStray, isName).filter(({ name }) => name === STRAY.name);
    const end = stray.lines.findIndex(({ text }) => text.startsWith('VD:')) + 1;
    return [
        ...blocksOf(
            lines.filter((line) => !isGroup(line)),
            isName,
        ),
        { ...stray, lines: stray.lines.slice(0, end) },
    ].map(toMonster);
}

function toMonster({ name, page, lines }) {
    const first = lines.findIndex(isSection);
    const start = first < 0 ? lines.length : first;
    const facts = lines.slice(0, start);
    const kind = facts.filter(({ runs }) => runs[0].italic);
    const fields = fieldsOf(facts.filter((line) => !line.runs[0].italic && !isScores(line)));
    const scores = abilities(facts.filter(isScores), CORRECTIONS[name]?.scores);
    const { sections, legendary } = sectionsOf(lines.slice(start));
    const names = known('monsters', name);
    const { type, ...others } = kindOf(plain(kind));
    return {
        ...names,
        page,
        emblem: emblemOf(names.english, type),
        type,
        ...others,
        armorClass: Number(fields.CA),
        initiative: signed(fields.Iniciativa),
        ...hitPoints(fields.PG),
        speed: speedOf(fields.Velocidad),
        abilities: scores,
        details: Object.fromEntries(
            Object.entries(DETAILS).flatMap(([label, key]) =>
                fields[label] ? [[key, fields[label]]] : [],
            ),
        ),
        ...challenge(fields.VD),
        ...sections,
        ...(legendary && { legendary }),
    };
}

/** From "Dragón Enorme (cromático), caótico malvado" and also "Enjambre Grande de bestias Diminutas, sin alineamiento". */
function kindOf(text) {
    const [, what, alignment] = /^(.*?), ([^,]+)$/.exec(text);
    const [, kind, tags = ''] = /^([^(]*?)\s*(?:\(([^)]*)\))?$/.exec(what);
    const swarm = /^Enjambre (\S+) de (bestias|muertos vivientes) (\S+)$/.exec(kind);
    const type = Object.keys(TYPES).find((each) => kind.startsWith(each));
    const sizes = swarm ? [swarm[1]] : kind.slice(type.length).trim().split(' o ');
    return {
        type: swarm ? (swarm[2] === 'bestias' ? 'BEAST' : 'UNDEAD') : TYPES[type],
        sizes: sizes.map(sizeOf),
        ...(swarm && { swarmOf: sizeOf(swarm[3]) }),
        tags,
        alignment,
    };
}

function sizeOf(word) {
    return SIZES[Object.keys(SIZES).find((each) => word.startsWith(each))];
}

/** Everything that is "label: value", although it goes on in the next line. */
function fieldsOf(lines) {
    const fields = {};
    let label;
    for (const { runs, size } of lines) {
        if (size < 7) {
            continue;
        }
        runs.forEach(({ text, bold }, i) => {
            if (bold && text.trim().endsWith(':')) {
                label = text.trim().slice(0, -1);
                fields[label] = '';
            } else if (label) {
                fields[label] = i ? fields[label] + text : joined(fields[label], text);
            }
        });
    }
    return Object.fromEntries(Object.entries(fields).map(([key, value]) => [key, tidy(value)]));
}

/** Of each one, its score and the bonus of its saving throws. The modifier comes out of the score. */
function abilities(lines, corrections = {}) {
    const row = lines.map(({ text }) => text.replace(/ s ?ab /, ' Sab ')).join(' ');
    const found = [...row.matchAll(/(Fue|Des|Con|Int|Sab|Car) (\d+) ([+−]\d+) ([+−]?\d+)/g)];
    return Object.fromEntries(
        found.map(([, name, score, , save]) => [
            ABILITIES[name],
            { score: Number(score), save: corrections[ABILITIES[name]] ?? signed(save) },
        ]),
    );
}

const signed = (text) => Number(/^[+−]?\d+/.exec(text)[0].replace('−', '-'));
const number = (text) => Number(text.replace(/\s/g, ''));

function hitPoints(text) {
    const [, average, dice] = /^(\d+) \(([^)]+)\)$/.exec(text);
    return { hitPoints: Number(average), hitDice: dice.replace('−', '-') };
}

const speedOf = (text) => text.replace(/\.$/, '');

/** From "10 (5900 PX o 7200 en la guarida; BC +4)". */
function challenge(text) {
    const [, level, points, lair, bonus] =
        /^([\d/]+) \(([\d ]+) PX(?: [ou] ([\d ]+) en la guarida)?; BC \+(\d+)\)$/.exec(text);
    return {
        challenge: level,
        experience: number(points),
        ...(lair && { experienceInLair: number(lair) }),
        proficiency: Number(bonus),
    };
}

function sectionsOf(lines) {
    const sections = {};
    let intro = [];
    let section;
    let trait;
    for (const line of lines) {
        if (isSection(line)) {
            section = SECTIONS[line.text];
            sections[section] = [];
            trait = undefined;
        } else if (isTrait(line) && !isUnfinished(trait)) {
            trait = { page: line.page, lines: [line] };
            sections[section].push(trait);
        } else if (trait) {
            trait.lines.push(line);
        } else {
            intro.push(line);
        }
    }
    const usual = /: (\d+) \((\d+) en la guarida\)/.exec(plain(intro));
    return {
        sections: Object.fromEntries(
            Object.entries(sections).map(([key, traits]) => [key, traits.map(toFeature)]),
        ),
        legendary: usual && { times: Number(usual[1]), timesInLair: Number(usual[2]) },
    };
}

/** A long name goes on in the next line, until its full stop. */
const isUnfinished = (trait) =>
    trait &&
    trait.lines.every(isTrait) &&
    !/\.$/.test(trait.lines.at(-1).text) &&
    trait.lines.length < 3 &&
    trait.lines.every(({ runs }) => runs.length === 1);

function toFeature({ lines }) {
    const name = [];
    const rest = [];
    for (const line of lines) {
        const at = rest.length ? 0 : line.runs.findIndex(({ bold, italic }) => !(bold && italic));
        if (at === -1) {
            name.push(line);
        } else {
            if (at > 0) {
                name.push({
                    text: line.runs
                        .slice(0, at)
                        .map(({ text }) => text)
                        .join(''),
                });
            }
            rest.push({ ...line, runs: line.runs.slice(Math.max(at, 0)) });
        }
    }
    // Sometimes the full stop after the name is not in bold.
    return { ...usesOf(plain(name).replace(/\.$/, '')), text: prose(rest).replace(/^\. ?/, '') };
}

/** What is between brackets behind a name says how many times it can be used, or else it is part of the name. */
function usesOf(title) {
    const [, name, note] = /^(.*?) \(([^)]*)\)$/.exec(title) ?? [undefined, title, ''];
    const day = /^(\d)\/día(?: o (\d)\/día en la guarida)?$/.exec(note);
    const again = /^recarga (\d)(?:–6)?$/i.exec(note);
    if (day) {
        return {
            name,
            uses: {
                per: 'DAY',
                times: Number(day[1]),
                ...(day[2] && { timesInLair: Number(day[2]) }),
            },
        };
    }
    if (again) {
        return { name, uses: { per: 'RECHARGE', times: 1, from: Number(again[1]) } };
    }
    if (/^se recarga tras un descanso/.test(note)) {
        return { name, uses: { per: 'REST', times: 1 } };
    }
    const mixed = /^(\d)\/día; (.*)$/.exec(note);
    return mixed
        ? { name: `${name} (${mixed[2]})`, uses: { per: 'DAY', times: Number(mixed[1]) } }
        : { name: title };
}
