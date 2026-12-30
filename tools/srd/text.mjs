import { corrected } from './corrections.mjs';

/** How much further from the margin the first line of a paragraph begins. */
const INDENT = [4, 16];
/** Where the text of a box begins. It is in the middle of another text, and has nothing to do with it. */
const BOX = 8.4;
const CUT_WORD = /([a-záéíóúñü])[-‑\u00ad](\**)$/i;
const BULLET = '•';
/** The name of a point. A word in bold is only the name of a creature. */
const isLabel = ({ text, bold, italic }) => bold && !italic && /[.:]\s*$/.test(text);
/** No paragraph begins with a small letter. */
const STARTS = /^[*“"¡¿(†]*[A-ZÁÉÍÓÚÑ\d]/;

/** The size of the letters says what each line is. */
const near = (size, other) => Math.abs(size - other) < 0.1;
const isTitle = ({ size, runs }) => near(size, 10.5) && runs[0].bold;
const isHead = ({ size, runs }) => near(size, 9.3) && runs[0].bold;
const isRow = ({ size }) => near(size, 9.5);
const isCreature = ({ size, runs }) => near(size, 15) && runs[0].bold;
const isSection = ({ size, runs }) => near(size, 12) && !runs[0].bold;
const isSubtitle = ({ size, runs }) => (near(size, 12) || near(size, 14)) && runs[0].bold;
const isScores = ({ size, text }) => near(size, 9.8) && /^(Fue|Int)\b/.test(text);
const isOfACreature = (line) => line.size < 9.75 || isScores(line) || isSection(line);
const isInColumns = ({ size, cells, text }) =>
    near(size, 10) && cells.length > 1 && !text.startsWith(BULLET);
const isTiny = ({ size, text }) => size < 7 && text !== '†';
const isBox = ({ size, indent, runs }) =>
    indent > BOX && (near(size, 9) || (near(size, 11) && runs[0].bold));

/**
 * Everything that a text can have: paragraphs, lists, tables, and in some spells the creature that comes when somebody
 * casts them. It is written with the same marks as the story of a campaign, which are a few of Markdown. The boxes go at
 * the end.
 */
export function prose(lines) {
    const blocks = [];
    let rest = lines.filter((line) => !isTiny(line) && !isBox(line));
    while (rest.length) {
        const read =
            isTitle(rest[0]) || isHead(rest[0])
                ? table
                : isCreature(rest[0])
                  ? creature
                  : isSubtitle(rest[0])
                    ? subtitle
                    : isInColumns(rest[0])
                      ? columns
                      : plainText;
        const [block, left] = read(rest);
        blocks.push(block);
        rest = left;
    }
    return corrected([...blocks, ...boxes(lines.filter(isBox))].join('\n\n'));
}

/** Takes the lines from the front while they are like that. */
function take(lines, isMine) {
    const end = lines.findIndex((line, i) => !isMine(line, i));
    return end < 0 ? [lines, []] : [lines.slice(0, end), lines.slice(end)];
}

function subtitle(all) {
    const [lines, left] = take(all, (line) => isSubtitle(line) && line.size === all[0].size);
    return [`## ${plain(lines)}`, left];
}

/** Several short names in two or three columns, to be read from top to bottom. */
function columns(all) {
    const [lines, left] = take(all, isInColumns);
    const starts = columnsOf(lines);
    const names = rowsOf(lines, starts).reduce(
        (before, row) => before.map((some, i) => (row[i] ? [...some, row[i]] : some)),
        starts.map(() => []),
    );
    const list = names.flat().reduce((some, name) => {
        const goesOn = some.length && /^[a-záéíóúñü]/.test(name);
        return goesOn ? [...some.slice(0, -1), joined(some.at(-1), name)] : [...some, name];
    }, []);
    return [list.map((name) => `- ${tidy(name)}`).join('\n'), left];
}

/** Their titles are in small capitals, which here are small letters. */
function boxes(lines) {
    const blocks = [];
    for (const line of lines) {
        if (near(line.size, 11)) {
            const title = line.text.toLowerCase();
            blocks.push([`## ${title[0].toUpperCase()}${title.slice(1)}`]);
        } else {
            blocks.at(-1).push({ ...line, indent: line.indent - 9.2 });
        }
    }
    return blocks.map(([title, ...text]) => `${title}\n\n${plainText(text)[0]}`);
}

/**
 * Makes paragraphs out of lines. A paragraph begins further from the margin. In a list it is the other way round: each
 * point begins with something in bold, or with a dot, and it is the rest of it that is further from the margin.
 */
function plainText(from) {
    const [lines, left] = take(
        from,
        (line, i) =>
            i === 0 ||
            ![isTitle, isHead, isCreature, isSubtitle, isInColumns].some((isAnother) =>
                isAnother(line),
            ),
    );
    const texts = [];
    let isAList = false;
    for (const { runs, indent, text, size } of lines) {
        const isPoint =
            text.startsWith(BULLET) || (texts.length > 0 && indent < 1 && isLabel(runs[0]));
        const isFurther = indent > INDENT[0] && indent < INDENT[1];
        const isNamed = isFurther && runs[0].bold && runs[0].italic;
        const isANote = near(size, 8) && /^[*†]/.test(text);
        const isAfterAList = isAList && indent < 1;
        const words = marked(runs).trim();
        if (isPoint) {
            texts.push([`- ${words.replace(BULLET, '').trim()}`]);
        } else if (isANote) {
            texts.push([words]);
        } else if (isAfterAList && !STARTS.test(words)) {
            // The paragraph had begun in the line before, which was as far from the margin as the ones of the list.
            texts.push([texts.at(-1).pop(), words]);
        } else if (
            !texts.length ||
            isNamed ||
            isAfterAList ||
            (isFurther && !isAList && STARTS.test(words))
        ) {
            texts.push([words]);
        } else {
            texts.at(-1).push(words);
        }
        isAList = isPoint || (isAList && isFurther && !isNamed);
    }
    const isALine = (text) => text.startsWith('- ');
    const together = texts
        .map((some) => some.reduce(joined))
        .reduce(
            (text, next, i, all) =>
                `${text}${isALine(next) && isALine(all[i - 1]) ? '\n' : '\n\n'}${next}`,
        );
    return [tidy(together), left];
}

/**
 * The lines of a table, as "| one | two |". To take up less space, some of them have the same columns twice, one half
 * next to the other: here one goes under the other.
 */
function table(all) {
    const [titles, afterTitle] = take(all, isTitle);
    const [head, afterHead] = headOf(afterTitle);
    // The head is there again when the table goes on in the next column.
    const [lines, left] = take(afterHead, (line) => isRow(line) || isHead(line));
    const rows = lines.filter((line) => !isHead(line));
    const columns = columnsOf(rows);
    const names = namesOf(head, columns);
    const title = titles[0]?.cells.map(cellText) ?? [];
    const half = columns.length / 2;
    const isDouble = columns.length > 2 && names.slice(0, half).join() === names.slice(half).join();
    const text = isDouble
        ? [0, half].map((start) =>
              rowsOf(
                  only(rows, columns.slice(start, start + half), columns),
                  columns.slice(start, start + half),
              ),
          )
        : [rowsOf(rows, columns)];
    const parts = isDouble && title.length < 2 ? [text.flat()] : text;
    const before = parts.length > 1 ? title : [titles.map(cellText).reduce(joined, '')];
    return [
        parts
            .map((some, i) => [
                ...(before[i] ? [`${tidy(before[i])}\n`] : []),
                ...[names.slice(0, some[0].length), some[0].map(() => '---'), ...some].map(asRow),
            ])
            .map((each) => each.join('\n'))
            .join('\n\n'),
        left,
    ];
}

/** Usually it is smaller than the rest. Otherwise, it ends in the line where the first name is in bold. */
function headOf(lines) {
    const end = isHead(lines[0]) ? -1 : lines.slice(0, 3).findIndex(({ runs }) => runs[0].bold);
    return end < 0 ? take(lines, isHead) : [lines.slice(0, end + 1), lines.slice(end + 1)];
}

const namesOf = (head, columns) =>
    head.reduce(
        (before, { cells }) =>
            placed(cells, columns).map((name, i) =>
                `${before[i]} ${name.replace(/(?<!\\)\*\*/g, '')}`.trim(),
            ),
        columns.map(() => ''),
    );

/** What each line has in these columns. */
const only = (rows, some, columns) =>
    rows
        .map(({ cells }) => ({
            cells: cells.filter(({ indent }) => some.includes(columns[nearest(columns, indent)])),
        }))
        .filter(({ cells }) => cells.length);

const asRow = (cells) => `| ${cells.map(tidy).join(' | ')} |`;

/** The row with the most columns says where they are. */
export const columnsOf = (rows) =>
    rows
        .reduce((widest, row) => (row.cells.length > widest.cells.length ? row : widest))
        .cells.map(({ indent }) => indent);

/**
 * What there is in each cell. A line with nothing in the first one, or with only one, goes on with the row before. When
 * it is in italics, it says what the rows under it are.
 */
export function rowsOf(lines, columns) {
    const rows = [];
    for (const { cells } of lines) {
        const row = placed(cells, columns);
        const isAGroup = cells.length === 1 && /^\*[A-ZÁÉÍÓÚ][^*]*\*$/.test(row[0]);
        const goesOn = !row[0] || cells.length === 1 || /^\**[a-záéíóúñü(]/.test(row[0]);
        if (rows.length && columns.length > 1 && !isAGroup && goesOn) {
            rows.push(rows.pop().map((text, i) => (row[i] ? joined(text, row[i]).trim() : text)));
        } else {
            rows.push(row);
        }
    }
    return rows;
}

const cellText = ({ runs }) => marked(runs).trim();

function placed(cells, columns) {
    const row = columns.map(() => '');
    cells.forEach((cell, i) => {
        const at = cells.length === columns.length ? i : nearest(columns, cell.indent);
        row[at] = `${row[at]} ${cellText(cell)}`.trim();
    });
    return row;
}

const nearest = (columns, indent) =>
    columns.reduce(
        (best, column, i) =>
            Math.abs(column - indent) < Math.abs(columns[best] - indent) ? i : best,
        0,
    );

/** A creature that only exists while the spell lasts. It is not in the bestiary, so all of it goes with the text. */
function creature([name, ...all]) {
    const [lines, left] = take(all, isOfACreature);
    const blocks = [`## ${name.text}`];
    const scores = lines.filter(isScores).flatMap(({ text }) => [...text.matchAll(SCORE)]);
    let rest = lines;
    while (rest.length) {
        let some;
        if (isSection(rest[0])) {
            [some, rest] = [rest[0], rest.slice(1)];
            blocks.push(`**${some.text}**`);
        } else if (isScores(rest[0])) {
            [, rest] = take(rest, isScores);
            const names = scores.map(([, ability]) => ABILITIES[ability] ?? ability);
            const values = scores.map(([, , score, modifier]) => `${score} (${modifier})`);
            blocks.push([names, scores.map(() => '---'), values].map(asRow).join('\n'));
        } else {
            [some, rest] = take(
                rest,
                (line, i) => i === 0 || !(isSection(line) || isScores(line) || beginsAnother(line)),
            );
            blocks.push(tidy(some.map(({ runs }) => marked(runs).trim()).reduce(joined)));
        }
    }
    return [blocks.join('\n\n'), left];
}

const ABILITIES = { sab: 'Sab' };
const SCORE = /(Fue|Des|Con|Int|[Ss]ab|Car) (\d+) ([+−]\d+) [+−]\d+/g;
const beginsAnother = ({ runs, indent }) => runs[0].bold && indent < 1;

/** The words that are in bold or in italics, between their marks. */
export function marked(runs) {
    return runs
        .map(({ text: raw, bold, italic }) => {
            // The one of a note is not a mark.
            const text = raw.replaceAll('*', '\\*');
            const mark = bold ? '**' : italic ? '*' : '';
            return mark && /[\p{L}\d]/u.test(text)
                ? text.replace(/^(\s*)(.*?)(\s*)$/s, `$1${mark}$2${mark}$3`)
                : text;
        })
        .join('');
}

/**
 * One text after another. The word that was cut at the end of the line is one again, and what was in italics on both
 * sides goes on without closing them.
 */
export function joined(before, after) {
    const mark = /(\*+)$/.exec(before)?.[1] ?? '';
    const goesOn = mark && after.startsWith(mark) && after[mark.length] !== '*';
    const start = goesOn ? before.slice(0, -mark.length) : before;
    const rest = goesOn ? after.slice(mark.length) : after;
    const isCut = CUT_WORD.test(start) && /^\**[a-záéíóúñü]/.test(rest);
    return isCut ? start.replace(CUT_WORD, '$1$2') + rest : `${start} ${rest}`.trimStart();
}

/** Spaces where nobody would put them, hyphens that are not the usual one, and italics that end inside a word. */
export const tidy = (text) =>
    text
        .replace(/\u00ad/g, '')
        .replace(/‑/g, '-')
        .replace(/[ \u00a0]+/g, ' ')
        .replace(/ ([,.;:)])/g, '$1')
        .replace(/\( /g, '(')
        .replace(/(?<![*\\])(\*[^*\n]+[a-záéíóúñü])\*([a-záéíóúñü]+)/g, '$1$2*')
        .trim();

/** Without any marks. */
export const plain = (lines) =>
    tidy(lines.reduce((text, line) => (text ? joined(text, line.text) : line.text), ''));
