import { blocksOf, isChapter, isEntry, isPart } from './blocks.mjs';
import { readLines } from './lines.mjs';
import { englishOf, known, slug } from './names.mjs';
import { plain, prose, tidy } from './text.mjs';
import { ABILITIES, namedIn, SKILLS } from './words.mjs';

const ORIGINS = [89, 93];
const FEATS = [94, 96];

const SIZES = { Mediano: 'MEDIUM', Pequeño: 'SMALL' };
const CATEGORIES = {
    'Dote de origen': 'ORIGIN',
    'Dote general': 'GENERAL',
    'Dote de estilo de combate': 'FIGHTING_STYLE',
    'Dote de don épico': 'EPIC_BOON',
};
/** The name of a trait is at the beginning of its paragraph, and ends in a dot. The one of a table does not. */
const TRAIT = /^\*\*([^*]+)\.\*\* /;

/** The species and the backgrounds of a character. */
export async function readOrigins(file) {
    const lines = await readLines(file, ...ORIGINS);
    const under = (title) => {
        const start = lines.findIndex((line) => isPart(line) && line.text === title);
        const end = lines.findIndex((line, i) => i > start && isChapter(line));
        return blocksOf(lines.slice(start + 1, end < 0 ? undefined : end), isEntry);
    };
    return {
        species: under('Descripciones de las especies').map(toSpecies),
        backgrounds: under('Descripciones de trasfondos').map(toBackground),
    };
}

/** What is written behind each label. It can take up several lines. */
function fieldsOf(lines) {
    const fields = {};
    let label;
    let rest = lines;
    for (const [i, line] of lines.entries()) {
        const [, name, text] = /^([\p{L} ]+): (.*)$/u.exec(line.text) ?? [];
        if (line.runs[0].bold && !line.runs[0].italic && name) {
            label = name;
            fields[label] = [{ text }];
        } else if (line.indent > 4 && line.indent < 16 && label && !/^Como /.test(line.text)) {
            fields[label].push({ text: line.text });
        } else {
            rest = lines.slice(i);
            break;
        }
    }
    const texts = Object.entries(fields).map(([key, some]) => [key, tidy(plain(some))]);
    return { fields: Object.fromEntries(texts), rest };
}

function toSpecies({ name, page, lines }) {
    const { fields, rest } = fieldsOf(lines);
    const size = fields['Tamaño'];
    return {
        ...known('species', name),
        page,
        creatureType: fields['Tipo de criatura'],
        size,
        sizes: Object.keys(SIZES)
            .filter((word) => size.includes(word))
            .map((word) => SIZES[word]),
        speed: Number(/^([\d,]+) m/.exec(fields.Velocidad)[1].replace(',', '.')),
        features: traitsOf(prose(rest)),
    };
}

/** A table goes with the trait that talks about it, wherever it is in the page. */
function traitsOf(text) {
    const traits = [];
    const tables = [];
    for (const paragraph of text.split('\n\n')) {
        const [, title] = /^\*\*([^*.]+)\*\*$/.exec(paragraph) ?? [];
        if (title) {
            tables.push([title, paragraph]);
        } else if (paragraph.startsWith('| ')) {
            tables.at(-1).push(paragraph);
        } else if (/^\*\*[^*]+ \([^*]+\)\.\*\*/.test(paragraph)) {
            // One of the choices of the trait before. Its name takes up two lines, and that is why it does not look like it.
            traits.at(-1).text += `\n- ${paragraph}`;
        } else if (TRAIT.test(paragraph)) {
            const [start, name] = TRAIT.exec(paragraph);
            traits.push({ key: slug(name), name, level: 1, text: paragraph.slice(start.length) });
        } else if (traits.length) {
            traits.at(-1).text += `\n\n${paragraph}`;
        }
    }
    for (const [title, ...table] of tables) {
        const owner = traits.find((trait) => trait.text.includes(`“${title}”`));
        owner.text += `\n\n${table.join('\n\n')}`;
    }
    return traits;
}

function toBackground({ name, page, lines }) {
    const { fields } = fieldsOf(lines);
    const [, feat, list = ''] = /^([^(]+?)(?: \((\p{L}+)\))? \(consulta/u.exec(fields.Dote);
    return {
        ...known('backgrounds', name),
        page,
        abilities: namedIn(fields['Puntuaciones de característica'], ABILITIES),
        feat: englishOf('feats', feat).id,
        ...(list && { featOption: slug(list) }),
        skills: namedIn(fields['Competencias en habilidades'], SKILLS),
        tools: fields['Competencia con herramientas'],
        equipment: fields.Equipo[0].toUpperCase() + fields.Equipo.slice(1),
    };
}

/** The feats of the document. The first line of each one says what kind it is, and what it asks for. */
export async function readFeats(file) {
    const lines = await readLines(file, ...FEATS);
    const start = lines.findIndex((line) => isPart(line) && line.text === 'Dotes de origen');
    return blocksOf(lines.slice(start), isEntry, isPart).map(({ name, page, lines: some }) => {
        const end = some.findIndex(({ runs }) => !runs[0].italic);
        const [, kind, requirements = ''] = /^([^(]+?)(?: \(requisitos?: (.*)\))?$/.exec(
            plain(some.slice(0, end)),
        );
        const text = prose(some.slice(end));
        return {
            ...known('feats', name),
            page,
            category: CATEGORIES[kind],
            requirements,
            repeatable: /\*\*Repetible\.\*\*/.test(text),
            text,
        };
    });
}
