import { blocksOf, isBold, isChapter, isEntry, isItalic, isPart } from './blocks.mjs';
import { readLines } from './lines.mjs';
import { known } from './names.mjs';
import { columnsOf, plain, prose, rowsOf, tidy } from './text.mjs';

const WEAPONS_PAGE = 99;
const ARMOR_PAGE = 100;
const TOOL_PAGES = [101, 102];
const WEIGHTS_PAGE = 103;
const GEAR_PAGES = [102, 108];

const WEAPONS = {
    'Armas cuerpo a cuerpo sencillas': 'SIMPLE_MELEE',
    'Armas a distancia sencillas': 'SIMPLE_RANGED',
    'Armas cuerpo a cuerpo marciales': 'MARTIAL_MELEE',
    'Armas a distancia marciales': 'MARTIAL_RANGED',
};
const ARMORS = {
    'Armaduras ligeras': 'LIGHT_ARMOR',
    'Armaduras medias': 'MEDIUM_ARMOR',
    'Armaduras pesadas': 'HEAVY_ARMOR',
    Escudos: 'SHIELD',
};
const TOOLS = { 'Herramientas de artesano': 'ARTISAN_TOOL', 'Otras herramientas': 'OTHER_TOOL' };
const TOOL_FACTS = {
    Característica: 'ability',
    Peso: 'weight',
    Utilizar: 'use',
    Fabricar: 'craft',
    Variantes: 'variants',
};
const NOTHING = '—';

const isTitle = (text) => (line) => line.size > 10.2 && line.size < 11 && line.text === text;
const isRow = ({ size }) => size > 9.4 && size < 9.6;
const isGroup = (line) => isItalic(line) && line.cells.length === 1;

/** Everything that can be bought, as it is written. */
export async function readEquipment(file) {
    return [
        ...(await readWeapons(file)),
        ...(await readArmor(file)),
        ...(await readTools(file)),
        ...(await readGear(file)),
    ];
}

async function readTable(file, page, title) {
    const lines = await readLines(file, page, page);
    const rows = lines.slice(lines.findIndex(isTitle(title))).filter(isRow);
    const columns = columnsOf(rows);
    const groups = [];
    for (const row of rows) {
        if (isGroup(row)) {
            groups.push({ name: row.text, lines: [] });
        } else {
            groups.at(-1).lines.push(row);
        }
    }
    return groups.flatMap(({ name, lines: some }) =>
        rowsOf(some, columns).map((cells) => ({ page, group: name, cells: cells.map(tidy) })),
    );
}

async function readWeapons(file) {
    const rows = await readTable(file, WEAPONS_PAGE, 'Armas');
    return rows.map(
        ({ page, group, cells: [name, damage, properties, mastery, weight, cost] }) => ({
            ...known('equipment', name),
            page,
            category: WEAPONS[group],
            cost,
            ...only({ weight }),
            facts: only({ damage, properties, mastery }),
            text: '',
        }),
    );
}

async function readArmor(file) {
    const rows = await readTable(file, ARMOR_PAGE, 'Armaduras');
    return rows.map(
        ({ page, group, cells: [name, armorClass, strength, stealth, weight, cost] }) => {
            const [, kind, donning] = /^(.*?) \(([^)]*)\)$/.exec(group);
            return {
                ...known('equipment', name),
                page,
                category: ARMORS[kind],
                cost,
                ...only({ weight }),
                facts: only({ armorClass, strength, stealth, donning }),
                text: '',
            };
        },
    );
}

async function readTools(file) {
    const lines = await readLines(file, ...TOOL_PAGES);
    let part;
    const parts = new Map(lines.map((line) => [line, (part = isPart(line) ? line.text : part)]));
    return blocksOf(lines, isEntry, (line) => isPart(line) || isChapter(line))
        .filter(({ lines: [first] }) => TOOLS[parts.get(first)] && isBold(first))
        .map(({ name: title, page, lines: some }) => {
            const { name, cost } = priced(title);
            const { weight, ...facts } = toolFacts(some);
            return {
                ...known('equipment', name),
                page,
                category: TOOLS[parts.get(some[0])],
                cost,
                ...only({ weight }),
                facts,
                text: '',
            };
        });
}

function toolFacts(lines) {
    const texts = {};
    let label;
    for (const { runs } of lines) {
        for (const { text, bold } of runs) {
            if (bold) {
                label = TOOL_FACTS[text.trim().replace(/:$/, '')];
                texts[label] = [];
            } else {
                texts[label].push({ text: text.trim() });
            }
        }
    }
    return only(Object.fromEntries(Object.entries(texts).map(([key, some]) => [key, plain(some)])));
}

/** What each thing weighs is only in a table, and everything else is where it is described. */
async function readGear(file) {
    const lines = await readLines(file, ...GEAR_PAGES);
    const start = lines.findIndex(
        (line) => isChapter(line) && line.text === 'Equipo de aventureros',
    );
    const isTheTable = ({ page }) => page === WEIGHTS_PAGE;
    const weights = weightsIn(lines.filter(isTheTable));
    return blocksOf(
        lines.slice(start).filter((line) => !isTheTable(line)),
        isEntry,
        isChapter,
    ).map(({ name: title, page, lines: some }) => {
        const { name, cost } = priced(title);
        return {
            ...known('equipment', name),
            page,
            category: 'GEAR',
            cost,
            ...only({ weight: weights.get(name) }),
            facts: {},
            text: prose(some),
        };
    });
}

function weightsIn(lines) {
    const rows = lines.filter(isRow);
    return new Map(
        rowsOf(rows, columnsOf(rows)).map(([name, weight]) => [
            tidy(name).replaceAll('*', ''),
            tidy(weight),
        ]),
    );
}

/** From "Aceite (1 pp)". */
function priced(title) {
    const [, name, cost] = /^(.*?) \((.*)\)$/.exec(title);
    return { name, cost: cost[0].toUpperCase() + cost.slice(1) };
}

/** Without the ones that have nothing. */
const only = (facts) =>
    Object.fromEntries(Object.entries(facts).filter(([, value]) => value && value !== NOTHING));
