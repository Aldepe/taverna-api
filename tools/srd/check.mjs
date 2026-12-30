import fs from 'node:fs';

/**
 * Compares the numbers of every monster, of every spell and of the tables of the classes with the ones of the English
 * document, which Open5e has as data. It says what does not agree, and somebody has to look at both documents to know
 * which one is right.
 */
const FOLDER = new URL('../../src/main/resources/catalogue/srd-5.2.1-es/', import.meta.url);
const OPEN5E = 'https://api.open5e.com/v2';

const mine = (name) =>
    fs
        .readFileSync(new URL(`${name}.jsonl`, FOLDER), 'utf8')
        .trim()
        .split('\n')
        .map((line) => {
            const { name: spanish, english, sheet } = JSON.parse(line);
            return { ...sheet, name: spanish, english };
        });

async function theirs(path) {
    const answer = await fetch(`${OPEN5E}/${path}/?document__key=srd-2024&limit=500`);
    const { results } = await answer.json();
    return new Map(results.map((each) => [each.name.replace('’', "'"), each]));
}

const number = (challenge) => challenge.split('/').reduce((one, other) => one / other);
const noSpaces = (text) => text.replaceAll(' ', '');
const abilities = (one) => Object.values(one).join();

const monster = (one) => ({
    armorClass: one.armorClass,
    hitPoints: one.hitPoints,
    hitDice: noSpaces(one.hitDice),
    challenge: Number(number(one.challenge)),
    experience: one.experience,
    initiative: one.initiative,
    scores: abilities(Object.values(one.abilities).map(({ score }) => score)),
    saves: abilities(Object.values(one.abilities).map(({ save }) => save)),
});
const theirMonster = (one) => ({
    armorClass: one.armor_class,
    hitPoints: one.hit_points,
    hitDice: noSpaces(one.hit_dice),
    challenge: Number(one.challenge_rating),
    experience: one.experience_points,
    initiative: one.initiative_bonus,
    scores: abilities(one.ability_scores),
    saves: abilities(one.saving_throws_all),
});

const spell = (one) => ({
    level: one.level,
    school: one.school.toLowerCase(),
    classes: one.classes
        .map((each) => each.toLowerCase())
        .sort()
        .join(),
    ritual: one.ritual,
    concentration: one.concentration,
    dice: dice(one.text),
    ...deed(one.deed ?? {}),
});
const theirSpell = (one) => ({
    level: one.level,
    school: one.school.key,
    classes: one.classes
        .map(({ key }) => key.replace(/^srd(-2024)?_/, ''))
        .sort()
        .join(),
    ritual: one.ritual,
    concentration: one.concentration,
    dice: dice(`${one.desc} ${one.higher_level ?? ''}`),
    save: one.saving_throw_ability?.toUpperCase() ?? '',
    attack: !!one.attack_roll,
    rolls: one.damage_roll ?? '',
});
const deed = ({ save = '', attack, rolls = [] }) => ({
    save,
    attack: !!attack,
    rolls: rolls[0]?.dice ?? '',
});
const dice = (text) => [...new Set(text.match(/\d+d\d+/g) ?? [])].sort().join();

for (const [name, path, ours, their] of [
    ['monsters', 'creatures', monster, theirMonster],
    ['spells', 'spells', spell, theirSpell],
]) {
    const others = await theirs(path);
    let same = 0;
    for (const entry of mine(name)) {
        const other = others.get(entry.english);
        if (!other) {
            console.log(`${entry.name}: Open5e does not have ${entry.english}`);
            continue;
        }
        const [one, two] = [ours(entry), their(other)];
        const wrong = Object.keys(one).filter((key) => one[key] !== two[key]);
        wrong.forEach((key) =>
            console.log(`${entry.name}: ${key} is ${one[key]}, and there ${two[key]}`),
        );
        same += wrong.length ? 0 : 1;
    }
    console.log(`${name}: ${same} of ${mine(name).length} are the same\n`);
}

/** What each column of a table is called there. The one of the monk has a mistake in its name. */
const COLUMNS = {
    channel: 'Channel Divinity',
    favoredEnemy: 'Favored Enemy',
    focus: 'Focus Points',
    inspiration: 'Bardic Die',
    invocations: 'Eldritch Invocations',
    martialArts: 'Martial Arts',
    mastery: 'Weapon Mastery',
    movement: 'Unarmoed Movement',
    rageDamage: 'Rage Damage',
    rages: 'Rages',
    secondWind: 'Second Wind',
    sneakAttack: 'Sneak Attack',
    sorcery: 'Sorcery Points',
};
const metres = (feet) => `${(feet * 0.3).toLocaleString('es')} m`;
const written = (value) =>
    `${value ?? ''}`
        .toLowerCase()
        .replace(/^(0|—|-)$/, '')
        .replace(/(\d+) ft\./, (_, feet) => metres(feet));

const classes = await theirs('classes');
for (const entry of mine('classes')) {
    const tables = new Map();
    for (const { name, data_for_class_table: cells } of classes.get(entry.english).features) {
        if (cells?.length) {
            const column = Array(20).fill('');
            cells.forEach((cell) => (column[cell.level - 1] = written(cell.column_value)));
            tables.set(name, column);
        }
    }
    const { cantrips, prepared, slots = [], kind } = entry.casting ?? {};
    const columns = [
        ...Object.entries(entry.columns).map(([key, values]) => [COLUMNS[key], values]),
        ['Cantrips', cantrips],
        ['Prepared Spells', prepared],
        ...(kind === 'PACT' ? [] : (slots.at(-1) ?? [])).map((_, place) => [
            ['1st', '2nd', '3rd', '4th', '5th', '6th', '7th', '8th', '9th'][place],
            slots.map((level) => level[place]),
        ]),
    ].filter(([name, values]) => tables.has(name) && values);
    const wrong = columns.filter(
        ([name, values]) => values.map(written).join() !== tables.get(name).join(),
    );
    wrong.forEach(([name, values]) =>
        console.log(
            `${entry.name}: ${name} is ${values.map(written)}, and there ${tables.get(name)}`,
        ),
    );
    console.log(
        `${entry.name}: ${columns.length - wrong.length} of ${columns.length} columns are the same`,
    );
}
