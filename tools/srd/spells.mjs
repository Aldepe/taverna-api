import { deedOf } from './deeds.mjs';
import { readLines } from './lines.mjs';
import { known } from './names.mjs';
import { plain, prose, tidy } from './text.mjs';

const PAGES = [118, 193];

const SCHOOLS = {
    Abjuración: 'ABJURATION',
    Adivinación: 'DIVINATION',
    Conjuración: 'CONJURATION',
    Encantamiento: 'ENCHANTMENT',
    Evocación: 'EVOCATION',
    Ilusionismo: 'ILLUSION',
    Nigromancia: 'NECROMANCY',
    Transmutación: 'TRANSMUTATION',
};
const CLASSES = {
    bardo: 'BARD',
    brujo: 'WARLOCK',
    clérigo: 'CLERIC',
    druida: 'DRUID',
    explorador: 'RANGER',
    hechicero: 'SORCERER',
    mago: 'WIZARD',
    paladín: 'PALADIN',
};
const FIELDS = {
    'Tiempo de lanzamiento': 'castingTime',
    Alcance: 'range',
    Componente: 'components',
    Componentes: 'components',
    Duración: 'duration',
};

const isBold = ({ runs }) => runs[0].bold && !runs[0].italic;
const isItalic = ({ runs }) => runs[0].italic && !runs[0].bold;
const isName = (line) => line.size > 11.5 && line.size < 13 && isBold(line);
const isChapter = ({ size }) => size > 17;
const isField = (line) => isBold(line) && fieldOf(line) !== undefined;
const fieldOf = ({ text }) => FIELDS[/^([^:]+):/.exec(text)?.[1]];

/** Every spell of the document, as it is written. */
export async function readSpells(file) {
    const blocks = [];
    let last;
    for (const line of await readLines(file, ...PAGES)) {
        if (isChapter(line)) {
            last = undefined;
        } else if (isName(line)) {
            // A long name goes on in the next line.
            if (last && !last.lines.length) {
                last.name += ` ${line.text}`;
            } else {
                last = { name: line.text, page: line.page, lines: [] };
                blocks.push(last);
            }
        } else {
            last?.lines.push(line);
        }
    }
    return blocks.map(toSpell);
}

function toSpell({ name, page, lines }) {
    const start = lines.findIndex(isField);
    const { fields, end } = fieldsOf(lines, start);
    const kind = kindOf(plain(lines.slice(0, start).filter(isItalic)));
    const text = prose(lines.slice(end));
    return {
        ...known('spells', name),
        page,
        ...kind,
        ...fields,
        ritual: /\britual\b/.test(fields.castingTime),
        concentration: fields.duration.startsWith('Concentración'),
        text,
        ...deedOf(name, text, kind.level),
    };
}

/** From "Evocación de nivel 3 (hechicero, mago)" and from "Truco de evocación (hechicero, mago)". */
function kindOf(text) {
    const [, cantrip, school, level = '0', classes] =
        /^(Truco de )?(\p{L}+)(?: de nivel (\d))? \(([^)]+)\)$/u.exec(text);
    const name = cantrip ? school[0].toUpperCase() + school.slice(1) : school;
    return {
        level: Number(level),
        school: SCHOOLS[name],
        classes: classes.split(', ').map((each) => CLASSES[each]),
    };
}

/** Each one can take up several lines, and the rest of them are further from the margin. */
function fieldsOf(lines, start) {
    const fields = {};
    let end = start;
    while (end < lines.length && isField(lines[end])) {
        const first = end++;
        while (lines[end].indent > 4) {
            end++;
        }
        fields[fieldOf(lines[first])] = tidy(plain(lines.slice(first, end)).replace(/^[^:]+:/, ''));
    }
    return { fields, end };
}
