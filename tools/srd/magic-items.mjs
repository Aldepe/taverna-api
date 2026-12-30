import { blocksOf, isChapter, isEntry, isItalic } from './blocks.mjs';
import { readLines } from './lines.mjs';
import { known } from './names.mjs';
import { plain, prose } from './text.mjs';

const PAGES = [228, 277];

const CATEGORIES = {
    Anillo: 'RING',
    Arma: 'WEAPON',
    Armadura: 'ARMOR',
    Bastón: 'STAFF',
    'Objeto maravilloso': 'WONDROUS',
    Pergamino: 'SCROLL',
    Poción: 'POTION',
    Vara: 'ROD',
    Varita: 'WAND',
};
const RARITIES = [
    [/^comun|^común/, 'COMMON'],
    [/^infrecuente/, 'UNCOMMON'],
    [/^muy rar/, 'VERY_RARE'],
    [/^rar[oa]/, 'RARE'],
    [/^legendari/, 'LEGENDARY'],
    [/^artefacto/, 'ARTIFACT'],
    [/^rareza variable|^la rareza/, 'VARIES'],
];

/** Every magic item of the document, as it is written. */
export async function readMagicItems(file) {
    const lines = await readLines(file, ...PAGES);
    // The first page also has the end of the chapter before.
    const start = lines.findIndex(
        (line) => isChapter(line) && line.text.startsWith('Objetos mágicos de la A'),
    );
    return blocksOf(lines.slice(start), isEntry, isChapter).map(toItem);
}

function toItem({ name, page, lines }) {
    const start = lines.findIndex((line) => !isItalic(line));
    return {
        ...known('magicItems', name),
        page,
        ...kindOf(plain(lines.slice(0, start)), name),
        text: prose(lines.slice(start)),
    };
}

/** From "Arma (cualquier espada), rara (requiere sintonización)". */
function kindOf(text, name) {
    const [, category, only = '', rarity, attunement = ''] =
        /^([^,(]+?)(?: \(([^)]*)\))?, (.*?)(?: \((requiere sintonización[^)]*)\))?$/.exec(text) ??
        [];
    const found = RARITIES.filter(([word]) => word.test(rarity)).map(([, key]) => key);
    if (!CATEGORIES[category] || !found.length) {
        throw new Error(`"${text}" does not say what ${name} is`);
    }
    // An object that is better the rarer it is says so in the same line: "infrecuente (+1), rara (+2) o muy rara (+3)".
    const isPlain = /^(común|infrecuente|muy rar[oa]|rar[oa]|legendari[oa]|artefacto)$/.test(
        rarity,
    );
    return {
        category: CATEGORIES[category],
        ...(only && { only }),
        rarity: isPlain ? found[0] : 'VARIES',
        ...(!isPlain && { rarities: rarity }),
        ...(attunement && { attunement }),
    };
}
