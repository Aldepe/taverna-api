/**
 * What each feature changes in the numbers of a character, so that nobody has to work it out by hand. The text of the
 * document says it in words, and this says it again for the server. What depends on the moment, such as "while you are
 * in a rage", is only in the text.
 */

const fixed = (value) => ({ fixed: value });
const column = (name) => ({ column: name });
const ability = (name, least = 1) => ({ ability: name, least });
const perLevel = (times = 1) => ({ perLevel: times });
const PROFICIENCY = { proficiency: true };
/** From each of these levels, this many: steps({ 2: 1, 17: 2 }). */
const steps = (levels) => ({
    steps: Object.entries(levels).map(([level, value]) => ({ level: Number(level), value })),
});
/** Dice that grow with the level: grows({ 1: '1d10', 5: '2d10' }). */
const grows = (levels) => ({
    steps: Object.entries(levels).map(([level, text]) => ({ level: Number(level), text })),
});
const dice = (text) => ({ text });

const LONG = 'LONG';
const SHORT = 'SHORT';

const bonus = (to, amount, more = {}) => ({ kind: 'BONUS', to, amount, ...more });
const proficient = (field, which, grade = 'PROFICIENT') => ({
    kind: 'PROFICIENCY',
    field,
    which,
    grade,
});
const unarmored = (abilities, shield) => ({ kind: 'UNARMORED', abilities, shield });
const raise = (name, value, most) => ({ kind: 'RAISE', ability: name, amount: fixed(value), most });
const resists = (...which) => ({ kind: 'DEFENCE', degree: 'RESISTANCE', which });
const immune = (...which) => ({ kind: 'DEFENCE', degree: 'IMMUNITY', which });
const sees = (sense, metres) => ({ kind: 'SENSE', sense, metres });
const moves = (move) => ({ kind: 'MOVE', move });
/** What can only be done a few times. "shortly" is how many come back with a short rest, when not all of them do. */
const uses = (name, amount, comeback, more = {}) => ({
    kind: 'USES',
    name,
    amount,
    comeback,
    ...more,
});
/** Always prepared. If it is free, it can be cast so many times without spending a slot. */
const spell = (id, more = {}) => ({ kind: 'SPELL', spell: id, ...more });
const once = { amount: fixed(1), comeback: LONG };
const atWill = { atWill: true };
const attacks = (times) => ({ kind: 'ATTACKS', amount: fixed(times) });
const critical = (from) => ({ kind: 'CRITICAL', amount: fixed(from) });
/** Something else to roll, usually on top of the damage of an attack. */
const extra = (name, roll) => ({ kind: 'EXTRA', name, roll });
const edge = (on, ...which) => ({ kind: 'EDGE', on, which });
const from = (level, change) => ({ ...change, level });

const roll = (what, as, plus) => ({ dice: what, as, ...(plus && { plus }) });
const HEAL = 'HEAL';
const DAMAGE = 'DAMAGE';
const TEMPORARY = 'TEMPORARY';
const CHECK = 'CHECK';

const choose = (of, amount, more = {}) => ({
    of,
    amount: typeof amount === 'number' ? fixed(amount) : amount,
    ...more,
});
const option = (name, changes = [], choices = []) => ({ name, changes, choices });
const cantrips = (count, ...lists) =>
    choose('SPELL', count, { key: 'trucos', lists, from: 0, to: 0 });
const feats = (category, amount = 1, more = {}) => choose('FEAT', amount, { category, ...more });
const mastery = (amount) => ({ choices: [choose('MASTERY', amount)] });
const MIND = ['INTELLIGENCE', 'WISDOM', 'CHARISMA'];
/** With which ability somebody casts what they have because of their blood or because of a feat. */
const castsWith = choose('ABILITY', 1, { key: 'aptitud', which: MIND });
const improvements = (...levels) => ({
    choices: [
        feats('GENERAL', steps(Object.fromEntries(levels.map((level, i) => [level, i + 1])))),
    ],
});
const EPIC = { choices: [feats('EPIC_BOON')] };
const TWO_ATTACKS = { changes: [attacks(2)] };
const DAMAGES = [
    'ácido',
    'contundente',
    'cortante',
    'frío',
    'fuego',
    'necrótico',
    'perforante',
    'psíquico',
    'radiante',
    'relámpago',
    'trueno',
    'veneno',
];
const oneToResist = (some) => ({
    choices: [
        choose('OPTION', 1, {
            options: some.map((each) => option(capital(each), [resists(each)])),
        }),
    ],
});
const capital = (text) => text[0].toUpperCase() + text.slice(1);
const potent = (name) => option('Lanzamiento potente', [bonus('CANTRIP_DAMAGE', ability(name))]);
const studied = (name, ...skills) => bonus('SKILL', ability(name), { which: skills });

const CLASSES = {
    barbarian: {
        'defensa-sin-armadura': { changes: [unarmored(['CONSTITUTION'], true)] },
        furia: {
            changes: [
                uses('Furia', column('rages'), LONG, { shortly: 1 }),
                extra('Furia', { plus: column('rageDamage'), as: DAMAGE }),
            ],
        },
        'maestria-con-armas': mastery(column('mastery')),
        'sentir-el-peligro': { changes: [edge('SAVE', 'DEXTERITY')] },
        'conocimiento-primigenio': { choices: [choose('SKILL', 1, { fromTheClass: true })] },
        'mejora-de-caracteristica': improvements(4, 8, 12, 16),
        'ataque-adicional': TWO_ATTACKS,
        'movimiento-rapido': { changes: [bonus('SPEED', fixed(3), { when: 'NO_HEAVY_ARMOR' })] },
        'instinto-salvaje': { changes: [edge('INITIATIVE')] },
        'golpe-brutal': {
            changes: [extra('Golpe brutal', roll(grows({ 9: '1d10', 17: '2d10' }), DAMAGE))],
        },
        'furia-persistente': { changes: [uses('Furia persistente', fixed(1), LONG)] },
        'don-epico': EPIC,
        'campeon-primordial': { changes: [raise('STRENGTH', 4, 25), raise('CONSTITUTION', 4, 25)] },
    },
    bard: {
        'inspiracion-bardica': {
            changes: [
                uses('Inspiración bárdica', ability('CHARISMA'), LONG, {
                    roll: roll(column('inspiration'), CHECK),
                }),
            ],
        },
        'aprendiz-de-mucho': { changes: [proficient('SKILL', [], 'HALF')] },
        pericia: { choices: [choose('EXPERTISE', steps({ 2: 2, 9: 4 }))] },
        'mejora-de-caracteristica': improvements(4, 8, 12, 16),
        'fuente-de-inspiracion': {
            changes: [
                uses('Inspiración bárdica', ability('CHARISMA'), SHORT, {
                    roll: roll(column('inspiration'), CHECK),
                }),
            ],
        },
        'don-epico': EPIC,
        'palabras-de-creacion': { changes: [spell('power-word-heal'), spell('power-word-kill')] },
    },
    warlock: {
        'invocaciones-sobrenaturales': {
            choices: [choose('OPTION', column('invocations'), { options: 'CLASS' })],
        },
        'astucia-magica': { changes: [uses('Astucia mágica', fixed(1), LONG)] },
        'mejora-de-caracteristica': improvements(4, 8, 12, 16),
        'contactar-patron': { changes: [spell('contact-other-plane', once)] },
        'arcanum-mistico': {
            choices: [6, 7, 8, 9].map((level) =>
                choose('SPELL', 1, {
                    key: `nivel-${level}`,
                    level: level * 2 - 1,
                    lists: ['WARLOCK'],
                    from: level,
                    to: level,
                    free: once,
                }),
            ),
        },
        'don-epico': EPIC,
    },
    cleric: {
        'orden-divina': {
            choices: [
                choose('OPTION', 1, {
                    options: [
                        option('Protector', [
                            proficient('WEAPON', ['MARTIAL']),
                            proficient('ARMOR', ['HEAVY']),
                        ]),
                        option(
                            'Taumaturgo',
                            [studied('WISDOM', 'ARCANA', 'RELIGION')],
                            [cantrips(1, 'CLERIC')],
                        ),
                    ],
                }),
            ],
        },
        'canalizar-divinidad': {
            changes: [
                uses('Canalizar divinidad', column('channel'), LONG, { shortly: 1 }),
                extra(
                    'Chispa divina',
                    roll(
                        grows({ 2: '1d8', 7: '2d8', 13: '3d8', 18: '4d8' }),
                        HEAL,
                        ability('WISDOM', 0),
                    ),
                ),
            ],
        },
        'mejora-de-caracteristica': improvements(4, 8, 12, 16),
        'golpes-benditos': {
            choices: [
                choose('OPTION', 1, {
                    options: [
                        option('Golpe divino', [
                            extra('Golpe divino', roll(grows({ 7: '1d8', 14: '2d8' }), DAMAGE)),
                        ]),
                        potent('WISDOM'),
                    ],
                }),
            ],
        },
        'intercesion-divina': { changes: [uses('Intercesión divina', fixed(1), LONG)] },
        'don-epico': EPIC,
    },
    druid: {
        druidico: { changes: [proficient('LANGUAGE', ['Druídico']), spell('speak-with-animals')] },
        'orden-primigenia': {
            choices: [
                choose('OPTION', 1, {
                    options: [
                        option('Guardián', [
                            proficient('WEAPON', ['MARTIAL']),
                            proficient('ARMOR', ['MEDIUM']),
                        ]),
                        option(
                            'Naturalista',
                            [studied('WISDOM', 'ARCANA', 'NATURE')],
                            [cantrips(1, 'DRUID')],
                        ),
                    ],
                }),
            ],
        },
        'companero-salvaje': { changes: [spell('find-familiar')] },
        'forma-salvaje': {
            changes: [uses('Forma salvaje', column('wildShape'), LONG, { shortly: 1 })],
            choices: [
                choose('BEAST', steps({ 2: 4, 4: 6, 8: 8 }), {
                    key: 'formas',
                    upTo: steps({ 2: 0.25, 4: 0.5, 8: 1 }),
                }),
            ],
        },
        'mejora-de-caracteristica': improvements(4, 8, 12, 16),
        'resurgimiento-salvaje': { changes: [uses('Resurgimiento salvaje', fixed(1), LONG)] },
        'furia-elemental': {
            choices: [
                choose('OPTION', 1, {
                    options: [
                        option('Golpe primordial', [
                            extra('Golpe primordial', roll(grows({ 7: '1d8', 15: '2d8' }), DAMAGE)),
                        ]),
                        potent('WISDOM'),
                    ],
                }),
            ],
        },
        'don-epico': EPIC,
        archidruida: { changes: [uses('Mago de la naturaleza', fixed(1), LONG)] },
    },
    ranger: {
        'enemigo-predilecto': {
            changes: [spell('hunters-mark', { amount: column('favoredEnemy'), comeback: LONG })],
        },
        'maestria-con-armas': mastery(2),
        'estilo-de-combate': {
            choices: [
                feats('FIGHTING_STYLE', 1, {
                    options: [option('Guerrero druídico', [], [cantrips(2, 'DRUID')])],
                }),
            ],
        },
        'explorador-habil': {
            choices: [choose('EXPERTISE', 1), choose('LANGUAGE', 2, { key: 'idiomas' })],
        },
        'mejora-de-caracteristica': improvements(4, 8, 12, 16),
        'ataque-adicional': TWO_ATTACKS,
        errante: {
            changes: [
                bonus('SPEED', fixed(3), { when: 'NO_HEAVY_ARMOR' }),
                moves('CLIMB'),
                moves('SWIM'),
            ],
        },
        pericia: { choices: [choose('EXPERTISE', 2)] },
        infatigable: {
            changes: [
                uses('Infatigable', ability('WISDOM'), LONG, {
                    roll: roll(dice('1d8'), TEMPORARY, ability('WISDOM', 0)),
                }),
            ],
        },
        'velo-de-la-naturaleza': {
            changes: [uses('Velo de la naturaleza', ability('WISDOM'), LONG)],
        },
        'sentidos-salvajes': { changes: [sees('BLINDSIGHT', 9)] },
        'don-epico': EPIC,
    },
    fighter: {
        'estilo-de-combate': { choices: [feats('FIGHTING_STYLE')] },
        'maestria-con-armas': mastery(column('mastery')),
        'tomar-aliento': {
            changes: [
                uses('Tomar aliento', column('secondWind'), LONG, {
                    shortly: 1,
                    roll: roll(dice('1d10'), HEAL, perLevel()),
                }),
            ],
        },
        'accion-subita': { changes: [uses('Acción súbita', steps({ 2: 1, 17: 2 }), SHORT)] },
        'mejora-de-caracteristica': improvements(4, 6, 8, 12, 14, 16),
        'ataque-adicional': TWO_ATTACKS,
        indomito: { changes: [uses('Indómito', steps({ 9: 1, 13: 2, 17: 3 }), LONG)] },
        'dos-ataques-adicionales': { changes: [attacks(3)] },
        'don-epico': EPIC,
        'tres-ataques-adicionales': { changes: [attacks(4)] },
    },
    sorcerer: {
        'hechiceria-innata': { changes: [uses('Hechicería innata', fixed(2), LONG)] },
        'fuente-de-magia': {
            changes: [uses('Puntos de hechicería', column('sorcery'), LONG, { pool: true })],
        },
        metamagia: {
            choices: [choose('OPTION', steps({ 2: 2, 10: 4, 17: 6 }), { options: 'CLASS' })],
        },
        'mejora-de-caracteristica': improvements(4, 8, 12, 16),
        'recuperacion-magica': { changes: [uses('Recuperación mágica', fixed(1), LONG)] },
        'don-epico': EPIC,
    },
    wizard: {
        'recuperacion-arcana': { changes: [uses('Recuperación arcana', fixed(1), LONG)] },
        academico: {
            choices: [
                choose('EXPERTISE', 1, {
                    which: ['ARCANA', 'HISTORY', 'INVESTIGATION', 'MEDICINE', 'NATURE', 'RELIGION'],
                }),
            ],
        },
        'mejora-de-caracteristica': improvements(4, 8, 12, 16),
        'maestria-sobre-conjuros': {
            choices: [1, 2].map((level) =>
                choose('SPELL', 1, {
                    key: `nivel-${level}`,
                    lists: ['WIZARD'],
                    from: level,
                    to: level,
                    free: atWill,
                }),
            ),
        },
        'don-epico': EPIC,
        'conjuros-caracteristicos': {
            choices: [
                choose('SPELL', 2, {
                    lists: ['WIZARD'],
                    from: 3,
                    to: 3,
                    free: { amount: fixed(1), comeback: SHORT },
                }),
            ],
        },
    },
    monk: {
        'artes-marciales': { changes: [{ kind: 'UNARMED', dice: column('martialArts') }] },
        'defensa-sin-armadura': { changes: [unarmored(['WISDOM'], false)] },
        'concentracion-de-monje': {
            changes: [uses('Puntos de concentración', column('focus'), SHORT, { pool: true })],
        },
        'metabolismo-asombroso': {
            changes: [
                uses('Metabolismo asombroso', fixed(1), LONG, {
                    roll: roll(column('martialArts'), HEAL, perLevel()),
                }),
            ],
        },
        'movimiento-sin-armadura': {
            changes: [bonus('SPEED', column('movement'), { when: 'UNARMORED' })],
        },
        'desviar-ataques': {
            changes: [
                extra('Desviar ataques', {
                    ...roll(dice('1d10'), CHECK, perLevel()),
                    ability: 'DEXTERITY',
                }),
            ],
        },
        'mejora-de-caracteristica': improvements(4, 8, 12, 16),
        'ataque-adicional': TWO_ATTACKS,
        'superviviente-disciplinado': { changes: [proficient('SAVE', [])] },
        'don-epico': EPIC,
        'cuerpo-y-mente': { changes: [raise('DEXTERITY', 4, 25), raise('WISDOM', 4, 25)] },
    },
    paladin: {
        'imponer-las-manos': {
            changes: [uses('Imponer las manos', perLevel(5), LONG, { pool: true })],
        },
        'maestria-con-armas': mastery(2),
        'castigo-de-paladin': { changes: [spell('divine-smite', once)] },
        'estilo-de-combate': {
            choices: [
                feats('FIGHTING_STYLE', 1, {
                    options: [option('Guerrero bendito', [], [cantrips(2, 'CLERIC')])],
                }),
            ],
        },
        'canalizar-divinidad': {
            changes: [uses('Canalizar divinidad', column('channel'), LONG, { shortly: 1 })],
        },
        'mejora-de-caracteristica': improvements(4, 8, 12, 16),
        'ataque-adicional': TWO_ATTACKS,
        'corcel-fiel': { changes: [spell('find-steed', once)] },
        'aura-de-proteccion': { changes: [bonus('SAVE', ability('CHARISMA'))] },
        'aura-de-coraje': { changes: [immune('asustado')] },
        'golpes-radiantes': { changes: [extra('Golpes radiantes', roll(dice('1d8'), DAMAGE))] },
        'don-epico': EPIC,
    },
    rogue: {
        'ataque-furtivo': {
            changes: [extra('Ataque furtivo', roll(column('sneakAttack'), DAMAGE))],
        },
        'jerga-de-ladrones': {
            changes: [proficient('LANGUAGE', ['Jerga de ladrones'])],
            choices: [choose('LANGUAGE', 1)],
        },
        'maestria-con-armas': mastery(2),
        pericia: { choices: [choose('EXPERTISE', steps({ 1: 2, 6: 4 }))] },
        'mejora-de-caracteristica': improvements(4, 8, 10, 12, 16),
        'mente-escurridiza': { changes: [proficient('SAVE', ['WISDOM', 'CHARISMA'])] },
        'don-epico': EPIC,
        'golpe-de-suerte': { changes: [uses('Golpe de suerte', fixed(1), SHORT)] },
    },
};

/** The invocations of the warlock. The metamagic of the sorcerer only has words. */
const OPTIONS = {
    'armadura-de-sombras': { changes: [spell('mage-armor', atWill)] },
    'castigo-arcano': {},
    'descarga-agonica': { changes: [bonus('CANTRIP_DAMAGE', ability('CHARISMA'))] },
    'don-de-las-profundidades': { changes: [moves('SWIM'), spell('water-breathing', once)] },
    'filo-sediento': TWO_ATTACKS,
    'hoja-devoradora': { changes: [attacks(3)] },
    'lecciones-de-los-primeros': { choices: [feats('ORIGIN')] },
    'maestro-de-las-formas-innumerables': { changes: [spell('alter-self', atWill)] },
    'mascara-de-los-mil-rostros': { changes: [spell('disguise-self', atWill)] },
    'pacto-de-la-cadena': { changes: [spell('find-familiar', atWill)] },
    'pacto-del-grimorio': {
        choices: [
            choose('SPELL', 3, { key: 'trucos', lists: [], from: 0, to: 0 }),
            choose('SPELL', 2, { key: 'rituales', lists: [], from: 1, to: 1, ritual: true }),
        ],
    },
    'paso-ascendente': { changes: [spell('levitate', atWill)] },
    'salto-sobrenatural': { changes: [spell('jump', atWill)] },
    'susurros-del-sepulcro': { changes: [spell('speak-with-dead', atWill)] },
    'uno-con-las-sombras': { changes: [spell('invisibility', atWill)] },
    'vigor-infernal': { changes: [spell('false-life', atWill)] },
    'vision-bruja': { changes: [sees('TRUESIGHT', 9)] },
    'visiones-brumosas': { changes: [spell('silent-image', atWill)] },
    'visiones-de-reinos-remotos': { changes: [spell('arcane-eye', atWill)] },
    'vista-del-diablo': { changes: [sees('DARKVISION', 36)] },
};

/** The spells of a terrain, by the level where each of them comes. */
const terrain = (name, resistance, first, ...later) =>
    option(name, [
        ...first.map((id) => spell(id)),
        ...later.map((id, i) => from(5 + i * 2, spell(id))),
        from(10, resists(resistance)),
    ]);

const SUBCLASSES = {
    'path-of-the-berserker': {
        frenesi: {
            changes: [extra('Frenesí', roll({ count: column('rageDamage'), sides: 6 }, DAMAGE))],
        },
        'presencia-intimidante': { changes: [uses('Presencia intimidante', fixed(1), LONG)] },
    },
    'college-of-lore': {
        'competencias-adicionales': { choices: [choose('SKILL', 3)] },
        'descubrimientos-magicos': {
            choices: [choose('SPELL', 2, { lists: ['CLERIC', 'DRUID', 'WIZARD'], from: 0, to: 9 })],
        },
    },
    'fiend-patron': {
        'la-suerte-del-oscuro': {
            changes: [
                uses('La suerte del Oscuro', ability('CHARISMA'), LONG, {
                    roll: roll(dice('1d10'), CHECK),
                }),
            ],
        },
        'resistencia-infernal': oneToResist(DAMAGES),
        'arrastrar-por-el-infierno': {
            changes: [
                uses('Arrastrar por el infierno', fixed(1), LONG, {
                    roll: roll(dice('8d10'), DAMAGE),
                }),
            ],
        },
    },
    'circle-of-the-land': {
        'ayuda-de-la-tierra': {
            changes: [
                extra(
                    'Ayuda de la tierra',
                    roll(grows({ 3: '2d6', 10: '3d6', 14: '4d6' }), DAMAGE),
                ),
            ],
        },
        'conjuros-del-circulo-de-la-tierra': {
            choices: [
                choose('OPTION', 1, {
                    options: [
                        terrain(
                            'Árido',
                            'fuego',
                            ['blur', 'fire-bolt', 'burning-hands'],
                            'fireball',
                            'blight',
                            'wall-of-stone',
                        ),
                        terrain(
                            'Polar',
                            'frío',
                            ['hold-person', 'fog-cloud', 'ray-of-frost'],
                            'sleet-storm',
                            'ice-storm',
                            'cone-of-cold',
                        ),
                        terrain(
                            'Templado',
                            'relámpago',
                            ['shocking-grasp', 'sleep', 'misty-step'],
                            'lightning-bolt',
                            'freedom-of-movement',
                            'tree-stride',
                        ),
                        terrain(
                            'Tropical',
                            'veneno',
                            ['ray-of-sickness', 'acid-splash', 'web'],
                            'stinking-cloud',
                            'polymorph',
                            'insect-plague',
                        ),
                    ],
                }),
            ],
        },
        'recuperacion-natural': { changes: [uses('Recuperación natural', fixed(1), LONG)] },
        'proteccion-de-la-naturaleza': { changes: [immune('envenenado')] },
    },
    hunter: {
        'el-cazador-y-la-presa': {
            choices: [
                choose('OPTION', 1, {
                    options: [
                        option('Azote de colosos', [
                            extra('Azote de colosos', roll(dice('1d8'), DAMAGE)),
                        ]),
                        option('Destructor de hordas'),
                    ],
                }),
            ],
        },
        'tacticas-defensivas': {
            choices: [
                choose('OPTION', 1, {
                    options: [
                        option('Defensa contra ataques múltiples'),
                        option('Escapar de la horda'),
                    ],
                }),
            ],
        },
    },
    champion: {
        'atleta-sobresaliente': { changes: [edge('INITIATIVE'), edge('SKILL', 'ATHLETICS')] },
        'critico-mejorado': { changes: [critical(19)] },
        'estilo-de-combate-adicional': { choices: [feats('FIGHTING_STYLE')] },
        'critico-superior': { changes: [critical(18)] },
        superviviente: { changes: [edge('DEATH')] },
    },
    'draconic-sorcery': {
        'resistencia-draconica': {
            changes: [bonus('HIT_POINTS', perLevel()), unarmored(['CHARISMA'], true)],
        },
        'afinidad-elemental': oneToResist(['ácido', 'frío', 'fuego', 'relámpago', 'veneno']),
        'alas-de-dragon': { changes: [uses('Alas de dragón', fixed(1), LONG)] },
        'companero-dragon': { changes: [spell('summon-dragon', once)] },
    },
    'warrior-of-the-open-hand': {
        'plenitud-de-cuerpo': {
            changes: [
                uses('Plenitud de cuerpo', ability('WISDOM'), LONG, {
                    roll: roll(column('martialArts'), HEAL, ability('WISDOM', 0)),
                }),
            ],
        },
        'palma-estremecedora': {
            changes: [extra('Palma estremecedora', roll(dice('10d12'), DAMAGE))],
        },
    },
    'oath-of-devotion': {
        'aura-de-entrega': { changes: [immune('hechizado')] },
        'halo-sagrado': { changes: [uses('Halo sagrado', fixed(1), LONG)] },
    },
    thief: { balconero: { changes: [moves('CLIMB')] } },
};

const dragon = (name, damage) => option(name, [resists(damage)]);
const giant = (name, change = {}) => option(name, [uses(name, PROFICIENCY, LONG, change)]);
const bloodline = (first, third, fifth) => [
    ...first,
    from(3, spell(third, once)),
    from(5, spell(fifth, once)),
];

const SPECIES = {
    dragonborn: {
        'linaje-draconico': {
            choices: [
                choose('OPTION', 1, {
                    options: [
                        dragon('Azul', 'relámpago'),
                        dragon('Blanco', 'frío'),
                        dragon('Bronce', 'relámpago'),
                        dragon('Cobre', 'ácido'),
                        dragon('Negro', 'ácido'),
                        dragon('Oro', 'fuego'),
                        dragon('Oropel', 'fuego'),
                        dragon('Plata', 'frío'),
                        dragon('Rojo', 'fuego'),
                        dragon('Verde', 'veneno'),
                    ],
                }),
            ],
        },
        'ataque-de-aliento': {
            changes: [
                uses('Ataque de aliento', PROFICIENCY, LONG, {
                    roll: roll(grows({ 1: '1d10', 5: '2d10', 11: '3d10', 17: '4d10' }), DAMAGE),
                }),
            ],
        },
        'vision-en-la-oscuridad': { changes: [sees('DARKVISION', 18)] },
        'vuelo-draconico': { changes: [from(5, uses('Vuelo dracónico', fixed(1), LONG))] },
    },
    elf: {
        'linaje-elfico': {
            choices: [
                choose('OPTION', 1, {
                    options: [
                        option(
                            'Alto elfo',
                            bloodline([spell('prestidigitation')], 'detect-magic', 'misty-step'),
                        ),
                        option(
                            'Drow',
                            bloodline(
                                [sees('DARKVISION', 36), spell('dancing-lights')],
                                'faerie-fire',
                                'darkness',
                            ),
                        ),
                        option(
                            'Elfo de los bosques',
                            bloodline(
                                [bonus('SPEED', fixed(1.5)), spell('druidcraft')],
                                'longstrider',
                                'pass-without-trace',
                            ),
                        ),
                    ],
                }),
                castsWith,
            ],
        },
        'sentidos-agudos': {
            choices: [choose('SKILL', 1, { which: ['INSIGHT', 'PERCEPTION', 'SURVIVAL'] })],
        },
        'vision-en-la-oscuridad': { changes: [sees('DARKVISION', 18)] },
    },
    dwarf: {
        'afinidad-con-la-piedra': { changes: [uses('Afinidad con la piedra', PROFICIENCY, LONG)] },
        'aguante-enano': { changes: [bonus('HIT_POINTS', perLevel())] },
        'resistencia-enana': { changes: [resists('veneno')] },
        'vision-en-la-oscuridad': { changes: [sees('DARKVISION', 36)] },
    },
    gnome: {
        'astucia-gnoma': { changes: [edge('SAVE', ...MIND)] },
        'linaje-gnomo': {
            choices: [
                choose('OPTION', 1, {
                    options: [
                        option('Gnomo de las rocas', [spell('prestidigitation'), spell('mending')]),
                        option('Gnomo de los bosques', [
                            spell('minor-illusion'),
                            spell('speak-with-animals', { amount: PROFICIENCY, comeback: LONG }),
                        ]),
                    ],
                }),
                castsWith,
            ],
        },
        'vision-en-la-oscuridad': { changes: [sees('DARKVISION', 18)] },
    },
    goliath: {
        'constitucion-poderosa': { changes: [{ kind: 'CARRY', amount: fixed(2) }] },
        'forma-grande': { changes: [from(5, uses('Forma grande', fixed(1), LONG))] },
        'linaje-gigante': {
            choices: [
                choose('OPTION', 1, {
                    options: [
                        giant('Abrasión del fuego', { roll: roll(dice('1d10'), DAMAGE) }),
                        giant('Caída de las colinas'),
                        giant('Excursión de las nubes'),
                        giant('Frío de la escarcha', { roll: roll(dice('1d6'), DAMAGE) }),
                        giant('Resistencia de la piedra', {
                            roll: roll(dice('1d12'), CHECK, ability('CONSTITUTION', 0)),
                        }),
                        giant('Trueno de la tormenta', { roll: roll(dice('1d8'), DAMAGE) }),
                    ],
                }),
            ],
        },
    },
    human: {
        diestro: { choices: [choose('SKILL', 1)] },
        ingenioso: { changes: [{ kind: 'INSPIRATION' }] },
        versatil: { choices: [feats('ORIGIN')] },
    },
    orc: {
        'aguante-incansable': { changes: [uses('Aguante incansable', fixed(1), LONG)] },
        'descarga-de-adrenalina': { changes: [uses('Descarga de adrenalina', PROFICIENCY, SHORT)] },
        'vision-en-la-oscuridad': { changes: [sees('DARKVISION', 36)] },
    },
    tiefling: {
        'legado-infernal': {
            choices: [
                choose('OPTION', 1, {
                    options: [
                        option(
                            'Abisal',
                            bloodline(
                                [resists('veneno'), spell('poison-spray')],
                                'ray-of-sickness',
                                'hold-person',
                            ),
                        ),
                        option(
                            'Ctónico',
                            bloodline(
                                [resists('necrótico'), spell('chill-touch')],
                                'false-life',
                                'ray-of-enfeeblement',
                            ),
                        ),
                        option(
                            'Infernal',
                            bloodline(
                                [resists('fuego'), spell('fire-bolt')],
                                'hellish-rebuke',
                                'darkness',
                            ),
                        ),
                    ],
                }),
                castsWith,
            ],
        },
        'presencia-sobrenatural': { changes: [spell('thaumaturgy')] },
        'vision-en-la-oscuridad': { changes: [sees('DARKVISION', 18)] },
    },
};

const increase = (points, most, which) => ({
    choices: [choose('INCREASE', points, { most, ...(which && { which }) })],
});
const learned = (name, list) =>
    option(
        name,
        [],
        [
            cantrips(2, list),
            choose('SPELL', 1, { key: 'conjuro', lists: [list], from: 1, to: 1, free: once }),
        ],
    );

const FEATS = {
    alert: { changes: [bonus('INITIATIVE', PROFICIENCY)] },
    skilled: { choices: [choose('SKILL_OR_TOOL', 3)] },
    'magic-initiate': {
        choices: [
            choose('OPTION', 1, {
                key: 'lista',
                options: [
                    learned('Clérigo', 'CLERIC'),
                    learned('Druida', 'DRUID'),
                    learned('Mago', 'WIZARD'),
                ],
            }),
            castsWith,
        ],
    },
    grappler: increase(1, 20, ['STRENGTH', 'DEXTERITY']),
    'ability-score-improvement': increase(2, 20),
    defense: { changes: [bonus('ARMOR_CLASS', fixed(1), { when: 'ARMORED' })] },
    archery: { changes: [bonus('RANGED_ATTACK', fixed(2))] },
    'boon-of-combat-prowess': increase(1, 30),
    'boon-of-truesight': { ...increase(1, 30), changes: [sees('TRUESIGHT', 18)] },
    'boon-of-irresistible-offense': increase(1, 30, ['STRENGTH', 'DEXTERITY']),
    'boon-of-fate': { ...increase(1, 30), changes: [uses('Mejorar el destino', fixed(1), SHORT)] },
    'boon-of-the-night-spirit': increase(1, 30),
    'boon-of-spell-recall': increase(1, 30, MIND),
    'boon-of-dimensional-travel': increase(1, 30),
};

export const CHANGES = { ...CLASSES, ...SUBCLASSES, ...SPECIES };
export const OF_OPTIONS = OPTIONS;
export const OF_FEATS = FEATS;
