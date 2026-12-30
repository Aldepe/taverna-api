import { isChapter, isEntry, isPart } from './blocks.mjs';
import { readLines } from './lines.mjs';
import { known, slug } from './names.mjs';
import { plain, prose, rowsOf, columnsOf, tidy } from './text.mjs';
import { ABILITIES, namedIn, skillsToChoose } from './words.mjs';

/** The pages of each class, and what there is in its table besides the features. */
const SLOTS = (most) => Array.from({ length: most }, (_, i) => `slots${i + 1}`);
const CLASSES = {
    Bárbaro: [32, 35, ['rages', 'rageDamage', 'mastery']],
    Bardo: [35, 40, ['inspiration', 'cantrips', 'prepared', ...SLOTS(9)]],
    Brujo: [40, 47, ['invocations', 'cantrips', 'prepared', 'pactSlots', 'pactLevel']],
    Clérigo: [47, 52, ['channel', 'cantrips', 'prepared', ...SLOTS(9)]],
    Druida: [52, 58, ['wildShape', 'cantrips', 'prepared', ...SLOTS(9)]],
    Explorador: [58, 62, ['favoredEnemy', 'prepared', ...SLOTS(5)]],
    Guerrero: [62, 64, ['secondWind', 'mastery']],
    Hechicero: [64, 71, ['sorcery', 'cantrips', 'prepared', ...SLOTS(9)]],
    Mago: [71, 77, ['cantrips', 'prepared', ...SLOTS(9)]],
    Monje: [77, 81, ['martialArts', 'focus', 'movement']],
    Paladín: [81, 86, ['channel', 'prepared', ...SLOTS(5)]],
    Pícaro: [86, 88, ['sneakAttack']],
};
const LEVELS = 20;
const FIELDS = {
    'Característica principal': 'primary',
    'Dado de puntos de golpe': 'die',
    'Competencias en tiradas de salvación': 'saves',
    'Competencias en habilidades': 'skills',
    'Competencias con armas': 'weapons',
    'Competencias con herramientas': 'tools',
    'Entrenamiento con armaduras': 'armor',
    'Equipo inicial': 'equipment',
};
const NOTHING = '—';

const isTitle = ({ size, runs }) => size > 10.2 && size < 11 && runs[0].bold;
const isRow = ({ size }) => size > 9.2 && size < 9.6;
/** "Nivel 7: Instinto salvaje". */
const LEVEL = /^Nivel (\d+): (.*)$/;

/** The classes of the document, each one with its table and its features, and their subclasses apart. */
export async function readClasses(file) {
    const classes = [];
    const subclasses = [];
    for (const [name, [from, to, columns]] of Object.entries(CLASSES)) {
        const lines = only(name, await readLines(file, from, to));
        const { block: basics, rest } = tableOf(
            lines,
            `Atributos básicos de ${name.toLowerCase()}`,
        );
        const { block: levels, rest: text } = tableOf(rest, `Rasgos de ${name.toLowerCase()}`);
        const parts = cut(text, isPart);
        const names = known('classes', name);
        classes.push({
            ...names,
            page: basics[0].page,
            ...basicsOf(basics),
            ...levelsOf(levels, columns),
            multiclass: prose(under(parts, /^Convertirse en/, 'Como personaje multiclase')),
            features: featuresOf(partOf(parts, /^Rasgos de clase de/).lines),
            options: optionsOf(parts),
        });
        const subclass = partOf(parts, /^Subclase de/);
        const title = subclass.name.replace(/^Subclase de [^:]+: /, '');
        const start = subclass.lines.findIndex(isEntry);
        subclasses.push({
            ...known('subclasses', title),
            page: subclass.page,
            class: names.id,
            text: prose(subclass.lines.slice(0, start)),
            features: featuresOf(subclass.lines),
        });
    }
    return { classes, subclasses };
}

/** A page can have the end of one class and the beginning of the next one. Their tables come before their name. */
function only(name, lines) {
    const table = `Rasgos de ${name.toLowerCase()}`;
    const start = lines.findIndex((line) => isTitle(line) && line.text === table);
    const own = lines.findIndex((line) => isChapter(line) && line.text === name);
    const first = Math.min(start, own);
    const next = lines.findIndex(
        (line, i) =>
            i > Math.max(start, own) &&
            ((isChapter(line) && line.text !== name) ||
                (isTitle(line) && /^Rasgos de \p{L}+$/u.test(line.text))),
    );
    const end = next < 0 ? lines.length : next;
    return lines.slice(first, end).filter((line) => !isChapter(line));
}

function tableOf(lines, title) {
    const start = lines.findIndex((line) => isTitle(line) && line.text === title);
    const length = lines.slice(start + 1).findIndex((line) => !isRow(line));
    return {
        block: lines.slice(start + 1, start + 1 + length),
        rest: [...lines.slice(0, start), ...lines.slice(start + 1 + length)],
    };
}

function basicsOf(lines) {
    const rows = rowsOf(lines, columnsOf(lines)).map((cells) =>
        cells.map((cell) => tidy(cell.replaceAll('*', ''))),
    );
    const facts = Object.fromEntries(
        rows.map(([label, value]) => {
            const key = FIELDS[label];
            if (!key) {
                throw new Error(`Nobody knows what "${label}" is`);
            }
            return [key, value];
        }),
    );
    return {
        die: Number(/^1d(\d+)/.exec(facts.die)[1]),
        primary: namedIn(facts.primary, ABILITIES),
        saves: namedIn(facts.saves, ABILITIES),
        skills: skillsToChoose(facts.skills),
        weapons: facts.weapons,
        armor: facts.armor === 'Ninguno' ? '' : facts.armor,
        tools: facts.tools ?? '',
        equipment: facts.equipment,
    };
}

/** What there is in each level. A row with a long list of features takes up several lines. */
function levelsOf(lines, columns) {
    const rows = [];
    for (const { cells } of lines) {
        const [level, bonus, features, ...others] = cells.map(({ runs }) =>
            runs
                .map(({ text }) => text)
                .join('')
                .trim(),
        );
        if (/^\d+$/.test(level) && /^\+\d$/.test(bonus)) {
            rows.push({ features, values: others });
        } else if (rows.length && cells.length === 1) {
            rows.at(-1).features = plain([{ text: rows.at(-1).features }, { text: level }]);
        }
    }
    const isWrong =
        rows.length !== LEVELS || rows.some(({ values }) => values.length !== columns.length);
    if (isWrong) {
        throw new Error(`The table with ${columns} has not been understood`);
    }
    const column = (name) => {
        const at = columns.indexOf(name);
        return at < 0 ? undefined : rows.map(({ values }) => numberOf(values[at]));
    };
    const slots = columns.filter((name) => /^slots/.test(name)).map(column);
    const pact = columns.includes('pactSlots');
    const isCaster = slots.length || pact;
    return {
        levels: rows.map(({ features }) =>
            features === NOTHING ? [] : features.split(/, (?![^(]*\))/).map(capital),
        ),
        columns: Object.fromEntries(
            columns
                .filter((name) => !/^(slots|pact|cantrips|prepared)/.test(name))
                .map((name) => [name, column(name)]),
        ),
        ...(isCaster && {
            casting: {
                ...(columns.includes('cantrips') && { cantrips: column('cantrips') }),
                prepared: column('prepared'),
                slots: rows.map((_, i) =>
                    pact
                        ? [...Array(column('pactLevel')[i] - 1).fill(0), column('pactSlots')[i]]
                        : slots.map((some) => some[i]).filter(Boolean),
                ),
            },
        }),
    };
}

const capital = (text) => text[0].toUpperCase() + text.slice(1);

/** A dash is nothing, and "1d6", "+2" and "+3 m" are read later. */
function numberOf(text) {
    if (text === NOTHING) {
        return 0;
    }
    return /^\d+$/.test(text) ? Number(text) : text;
}

function partOf(parts, name) {
    const part = parts.find((each) => name.test(each.name));
    if (!part) {
        throw new Error(`There is nothing called ${name}`);
    }
    return part;
}

const under = (parts, name, title) =>
    cut(partOf(parts, name).lines, isEntry).find((each) => each.name === title).lines;

/** Each feature with the level where it comes. The ones that come again have the rest of their levels in the table. */
export function featuresOf(lines) {
    const keys = new Set();
    return cut(lines, isEntry)
        .filter(({ name }) => LEVEL.test(name))
        .map(({ name: title, lines: text }) => {
            const [, level, name] = LEVEL.exec(title);
            const key = keys.has(slug(name)) ? `${slug(name)}-${level}` : slug(name);
            keys.add(key);
            return { key, name, level: Number(level), text: prose(text) };
        });
}

/** The invocations of a warlock and the metamagic of a sorcerer, which are after the features. */
function optionsOf(parts) {
    const part = parts.find(({ name }) => /^Opciones de/.test(name));
    return part
        ? cut(part.lines, isEntry).map(({ name, lines }) => ({
              key: slug(name),
              name,
              text: prose(lines),
          }))
        : [];
}

/** What is under each heading. A long one takes up two lines. */
function cut(lines, isHeading) {
    const blocks = [];
    for (const line of lines) {
        const last = blocks.at(-1);
        if (!isHeading(line)) {
            last?.lines.push(line);
        } else if (last && !last.lines.length && !/^Nivel/.test(line.text)) {
            last.name += ` ${line.text}`;
        } else {
            blocks.push({ name: line.text, page: line.page, lines: [] });
        }
    }
    return blocks;
}
