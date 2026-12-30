import { isChapter, isEntry, isItalic, isPart } from './blocks.mjs';
import { readLines } from './lines.mjs';
import { englishOf, slug } from './names.mjs';
import { plain, prose } from './text.mjs';

/** What is between square brackets behind a name of the glossary. */
const TAGS = {
    acción: 'ACTION',
    actitud: 'GLOSSARY',
    estado: 'CONDITION',
    peligro: 'DANGER',
    'área de efecto': 'GLOSSARY',
};

/**
 * What the document has to say besides the monsters, the spells and the things. Each part goes from a heading of the
 * first size to another one. Every heading of the second size is an entry, and under some of them, also the ones of the
 * third. The short ones are easier to read whole.
 */
const PARTS = [
    {
        family: 'PLAY',
        pages: [5, 20],
        from: 'El ritmo de juego',
        whole: ['Las seis características', 'Interacciones sociales'],
    },
    {
        family: 'PLAY',
        pages: [114, 118],
        from: 'Obtener conjuros',
        to: 'Descripciones de conjuros',
        whole: ['Obtener conjuros'],
    },
    {
        family: 'PLAY',
        pages: [211, 211],
        from: 'Ritmo de viaje',
        to: 'Crear un trasfondo',
        whole: ['Ritmo de viaje'],
    },
    { family: 'PLAY', pages: [221, 222], from: 'Encuentros de combate' },
    {
        family: 'WEAPON',
        pages: [97, 100],
        from: 'Armas',
        split: ['Propiedades', 'Propiedades de maestría'],
        table: 99,
    },
    {
        family: 'DANGER',
        pages: [212, 221],
        from: 'Maldiciones y enfermedades mágicas',
        to: 'Encuentros de combate',
        split: ['Enfermedades mágicas', 'Venenos de ejemplo', 'Trampas de ejemplo'],
    },
    {
        family: 'MAGIC',
        pages: [111, 112],
        from: 'Objetos mágicos',
        to: 'Fabricar objetos no mágicos',
    },
    {
        family: 'MAGIC',
        pages: [223, 228],
        from: 'Categorías de objetos mágicos',
        to: 'Objetos mágicos de la A a la Z',
        whole: [
            'Categorías de objetos mágicos',
            'Rareza de los objetos mágicos',
            'Activar un objeto mágico',
            'Fabricar objetos mágicos',
            'Objetos mágicos conscientes',
        ],
    },
    { family: 'PRICE', pages: [97, 97], from: 'Monedas', to: 'Armas' },
    {
        family: 'PRICE',
        pages: [109, 111],
        from: 'Monturas y vehículos',
        to: 'Objetos mágicos',
        whole: ['Monturas y vehículos', 'Gastos relativos al nivel de vida'],
    },
    {
        family: 'PRICE',
        pages: [112, 113],
        from: 'Fabricar objetos no mágicos',
        whole: ['Fabricar objetos no mágicos', 'Elaborar pergaminos de conjuro'],
    },
];
const GLOSSARY = { pages: [194, 210], from: 'Definiciones de las reglas' };

/** The title of a whole part of the document, which takes up a good piece of its first page. */
const isCover = ({ size }) => size > 20;

/** Every rule of the document, as it is written. */
export async function readRules(file) {
    const rules = await readGlossary(file);
    for (const part of PARTS) {
        rules.push(...(await readPart(file, part)));
    }
    return withIds(rules);
}

async function readGlossary(file) {
    const [chapter] = chaptersOf(await readLines(file, ...GLOSSARY.pages), GLOSSARY);
    return cut(chapter.lines, isEntry).map(({ name: title, page, lines }) => {
        const [, name, tag] = /^(.*?)(?: \[([^\]]+)\])?$/.exec(title);
        return {
            name,
            page,
            family: TAGS[tag] ?? 'GLOSSARY',
            ...(tag && { group: tag }),
            text: prose(lines),
        };
    });
}

async function readPart(file, { family, pages, split = [], whole = [], table, ...ends }) {
    const chapters = chaptersOf(await readLines(file, ...pages), ends);
    // The table comes after everything else, and it is what the beginning of the chapter talks about.
    const inTheTable = (line) => line.page === table;
    return chapters.flatMap((chapter) =>
        (whole.includes(chapter.name)
            ? [chapter]
            : [
                  {
                      ...chapter,
                      lines: [...until(chapter.lines, isPart), ...chapter.lines.filter(inTheTable)],
                  },
                  ...cut(
                      chapter.lines.filter((line) => !inTheTable(line)),
                      isPart,
                  ),
              ]
        )
            .flatMap((part) =>
                split.includes(part.name)
                    ? [{ ...part, lines: until(part.lines, isEntry) }, ...cut(part.lines, isEntry)]
                    : [part],
            )
            .filter(({ lines }) => lines.length)
            .map(({ name, page, lines }) => ({
                name,
                page,
                family,
                ...(name !== chapter.name && { group: chapter.name }),
                text: textOf(lines),
            })),
    );
}

/** The ones of this size that there are from one of them to another. */
function chaptersOf(lines, { from, to }) {
    const chapters = cut(
        lines.filter((line) => !isCover(line)),
        isChapter,
    );
    const start = chapters.findIndex(({ name }) => name === from);
    const end = to ? chapters.findIndex(({ name }) => name === to) : chapters.length;
    if (start < 0 || end < 0) {
        throw new Error(
            `There is nothing from "${from}" to "${to}": ${chapters.map(({ name }) => name).join(', ')}`,
        );
    }
    return chapters.slice(start, end);
}

const until = (lines, isHeading) => {
    const end = lines.findIndex(isHeading);
    return end < 0 ? lines : lines.slice(0, end);
};

/** What is under each heading. A long one takes up several lines. */
function cut(lines, isHeading) {
    const blocks = [];
    for (const line of lines) {
        const last = blocks.at(-1);
        if (!isHeading(line)) {
            last?.lines.push(line);
        } else if (last && !last.lines.length) {
            last.name += ` ${line.text}`;
        } else {
            blocks.push({ name: line.text, page: line.page, lines: [] });
        }
    }
    return blocks;
}

/** Under the name of a trap or of a poison it says what kind it is. */
function textOf(lines) {
    const isKind =
        lines.length > 1 && isItalic(lines[0]) && lines[0].runs.length === 1 && !isItalic(lines[1]);
    return isKind ? `*${plain([lines[0]])}*\n\n${prose(lines.slice(1))}` : prose(lines);
}

/** Two of them can have the same name in two chapters. */
function withIds(rules) {
    const ids = new Set();
    return rules.map((rule) => {
        const { id: known, ...names } = englishOf('rules', rule.name) ?? {};
        const short = known ?? slug(rule.name);
        const id = ids.has(short) ? slug(`${rule.group} ${rule.name}`) : short;
        if (ids.has(id)) {
            throw new Error(`There are two rules called ${id}`);
        }
        ids.add(id);
        return { id, ...names, ...rule };
    });
}
