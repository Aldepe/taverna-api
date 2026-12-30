import fs from 'node:fs';
import { getDocument } from 'pdfjs-dist/legacy/build/pdf.mjs';

/** Two pieces of text are in the same line when their heights are nearly the same. */
const SAME_LINE = 2.5;
/** Between two words there is at least this, and between two columns of a table a lot more. */
const SPACE = 0.9;
const COLUMN = 5.5;
/** Where each column begins. */
const LEFT = 63;
const RIGHT = 313.5;
/** Above and below these there is only the number of the page. */
const FOOT = 40;
const HEAD = 760;

/** The tables that take up both columns, by the page where they are. */
const WIDE_TABLES = {
    9: 'Habilidades',
    32: 'Rasgos de bárbaro',
    35: 'Rasgos de bardo',
    40: 'Rasgos de brujo',
    47: 'Rasgos de clérigo',
    52: 'Rasgos de druida',
    58: 'Rasgos de explorador',
    62: 'Rasgos de guerrero',
    65: 'Rasgos de hechicero',
    71: 'Rasgos de mago',
    77: 'Rasgos de monje',
    81: 'Rasgos de paladín',
    86: 'Rasgos de pícaro',
    91: 'Linajes élficos',
    93: 'Legados infernales',
    99: 'Armas',
    100: 'Armaduras',
    110: 'Vehículos acuáticos y aéreos',
    211: 'Terreno de viaje',
    234: 'Palancas del aparato del crustáceo',
};

/**
 * The lines of some pages, in the order in which somebody reads them: first the left column and then the right one.
 * Each one knows its page, how far from the margin it begins, how big its letters are, and its pieces, because in this
 * document the letters say what each thing is: a name in bold and italics is a trait, a bold one with a colon is a field.
 *
 * @param {string} file
 * @param {number} from
 * @param {number} to
 */
export async function readLines(file, from, to) {
    const pdf = await getDocument({
        data: new Uint8Array(fs.readFileSync(file)),
        fontExtraProperties: true,
        useSystemFonts: true,
        verbosity: 0,
    }).promise;
    const lines = [];
    for (let number = from; number <= to; number++) {
        const page = await pdf.getPage(number);
        // The names of the fonts are not known until the page has been prepared to be drawn.
        await page.getOperatorList();
        const { items } = await page.getTextContent({ disableCombineTextItems: true });
        const pieces = items
            .filter(
                ({ str, transform }) => str.trim() && transform[5] > FOOT && transform[5] < HEAD,
            )
            .map((item) => toPiece(item, fontName(page, item.fontName)));
        pieces.filter(isRaised).forEach((piece) => lower(piece, pieces));
        lines.push(
            ...inOrder(pieces, page.view[2] / 2 + 3, WIDE_TABLES[number]).map((line) => ({
                page: number,
                ...line,
            })),
        );
    }
    return lines;
}

function inOrder(pieces, middle, title) {
    const [top, bottom] = title ? heightOf(title, pieces) : [0, 0];
    const isWide = ({ y }) => y <= top && y > bottom;
    const wide = toLines(pieces.filter(isWide), LEFT);
    const others = pieces.filter((piece) => !isWide(piece));
    const left = toLines(
        others.filter(({ x }) => x < middle),
        LEFT,
    );
    const right = toLines(
        others.filter(({ x }) => x >= middle),
        RIGHT,
    );
    // The paragraph that it cuts in two goes on after it, so the table goes in front of the next heading.
    const above = left.filter(({ y }) => y >= bottom);
    const after = [...left.filter(({ y }) => y < bottom), ...right];
    const next = wide.length ? after.findIndex(({ size }) => size > 11) : 0;
    const end = next < 0 ? after.length : next;
    return [...above, ...after.slice(0, end), ...wide, ...after.slice(end)];
}

/** From its title to the first line under it with the letters of the text. */
function heightOf(title, pieces) {
    const top = toLines(pieces, LEFT).find(
        ({ text, size }) => size > 10.2 && size < 11 && text === title,
    ).y;
    const under = pieces
        .filter(({ y, size }) => y < top - SAME_LINE && size > 9.9)
        .map(({ y }) => y);
    return [top + SAME_LINE, Math.max(0, ...under) + SAME_LINE];
}

function fontName(page, id) {
    return page.commonObjs.has(id) ? (page.commonObjs.get(id).name ?? '') : '';
}

function toPiece({ str, transform, width }, font) {
    return {
        text: str,
        x: transform[4],
        y: transform[5],
        size: Math.abs(transform[3]),
        width,
        bold: /bold|black|heavy/i.test(font),
        italic: /ital|obli/i.test(font),
    };
}

const isRaised = ({ text, size }) => size < 7 && /^[23†]$/.test(text);

/** The one of the square metres is higher than its line, and alone it would be another line. */
function lower(piece, pieces) {
    const next = pieces.find(
        ({ x, y, width, size }) =>
            size > 7 &&
            piece.y > y &&
            piece.y - y < 7 &&
            (Math.abs(x + width - piece.x) < 2 || Math.abs(piece.x + piece.width - x) < 2),
    );
    if (next) {
        piece.text = { 2: '²', 3: '³' }[piece.text] ?? piece.text;
        piece.y = next.y;
    }
}

function toLines(pieces, margin) {
    const rows = [];
    for (const piece of [...pieces].sort((one, other) => other.y - one.y || one.x - other.x)) {
        const row = rows.at(-1);
        if (row && Math.abs(row.y - piece.y) < SAME_LINE) {
            row.pieces.push(piece);
        } else {
            rows.push({ y: piece.y, pieces: [piece] });
        }
    }
    return rows.map(({ y, pieces: row }) => ({
        y,
        ...toLine(
            row.sort((one, other) => one.x - other.x),
            margin,
        ),
    }));
}

function toLine(pieces, margin) {
    const cells = [];
    let end = -Infinity;
    for (const { text, x, width, size, bold, italic } of pieces) {
        const gap = x - end;
        if (gap > COLUMN) {
            cells.push({ indent: x - margin, runs: [] });
        }
        const { runs } = cells.at(-1);
        const last = runs.at(-1);
        const space = last && gap > SPACE && !/\s$/.test(last.text) && !/^\s/.test(text) ? ' ' : '';
        if (last && last.bold === bold && last.italic === italic) {
            last.text += space + text;
        } else {
            runs.push({ text: space + text, bold, italic, size });
        }
        end = x + width;
    }
    const runs = cells.flatMap(({ runs: some }, i) =>
        some.map((run, j) => (i && !j ? { ...run, text: ` ${run.text}` } : run)),
    );
    return {
        indent: cells[0].indent,
        size: Math.max(...runs.map((run) => run.size)),
        runs,
        cells,
        text: runs
            .map((run) => run.text)
            .join('')
            .trim(),
    };
}
