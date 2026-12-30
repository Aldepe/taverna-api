import { readEquipment } from './equipment.mjs';
import { mustBe, write } from './files.mjs';
import { readHeroes } from './heroes.mjs';
import { readMagicItems } from './magic-items.mjs';
import { readMonsters } from './monsters.mjs';
import { readRules } from './rules.mjs';
import { readSpells } from './spells.mjs';

/** The Spanish one of April 2025. */
const DOCUMENT = '9ecc1b980016b104004424a4323a65cdd6b396fce4f12b49bc524ebbab8088b5';
const FOLDER = new URL('../../src/main/resources/catalogue/srd-5.2.1-es/', import.meta.url);

const [, , file] = process.argv;
mustBe(file, DOCUMENT);
write(FOLDER, {
    monsters: await readMonsters(file),
    spells: await readSpells(file),
    equipment: await readEquipment(file),
    'magic-items': await readMagicItems(file),
    rules: await readRules(file),
    ...(await readHeroes(file)),
});
