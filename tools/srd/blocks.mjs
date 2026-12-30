/**
 * Cuts the lines into blocks, each one with the heading that it is under. A heading can take up two lines.
 *
 * @param {object[]} lines
 * @param {(line: object) => boolean} isHeading
 * @param {(line: object) => boolean} isAbove what ends a block without beginning another
 */
export function blocksOf(lines, isHeading, isAbove = () => false) {
    const blocks = [];
    let last;
    for (const line of lines) {
        if (isHeading(line)) {
            if (last && !last.lines.length) {
                last.name += ` ${line.text}`;
            } else {
                last = { name: line.text, page: line.page, lines: [] };
                blocks.push(last);
            }
        } else if (isAbove(line)) {
            last = undefined;
        } else {
            last?.lines.push(line);
        }
    }
    return blocks;
}

export const isBold = ({ runs }) => runs[0].bold && !runs[0].italic;
export const isItalic = ({ runs }) => runs[0].italic && !runs[0].bold;
export const isChapter = ({ size }) => size > 17;
export const isPart = (line) => line.size > 13.5 && line.size < 14.5 && isBold(line);
export const isEntry = (line) => line.size > 11.5 && line.size < 13 && isBold(line);
