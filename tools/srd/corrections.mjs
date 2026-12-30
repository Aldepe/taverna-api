/** What is not right in the document itself. Each one says how that is known. */
export const CORRECTIONS = {
    // Its sign is missing. The modifier next to it is −2, and it is −2 in the English document too.
    'Dragón blanco joven': { scores: { intelligence: -2 } },
};

/** What is not right in a text: a word without its hyphen or without its space, and italics out of their place. */
const TEXTS = [
    ['carca jeante', 'carcajeante'],
    ['laclase', 'la clase'],
    ['*Desplazamiento* entre planos', '*Desplazamiento entre planos*'],
    ['Amas sencillas', 'Armas sencillas'],
    ['mientras estas enfurecido', 'mientras estás enfurecido'],
    [/en el d20 por un 10$/, 'en el d20 por un 10.'],
    // The title of a box takes up two lines.
    [
        ' **conjuros**\n\n## Ampliar y sustituir un libro de\n',
        '\n\n## Ampliar y sustituir un libro de conjuros\n',
    ],
    // It is about the last of the effects, and the table of the class is between them.
    [
        /(Para usar este efecto, debes llevar contigo [^.]*\.)\n\n(.*?\*\*Veneno.*?se librará del efecto\.)/s,
        '$2 $1',
    ],
    // Over three of its columns there is a line that says what they are.
    ['——— Dificultad del encuentro ——— Baja', 'Baja'],
    [
        /^\| Agua \| \*Caminar.*$/m,
        '| Agua | *Caminar sobre el agua* (2 cargas), *crear o destruir agua* (1 carga), *muro de hielo* (3 cargas), ' +
            '*tormenta de hielo* (2 cargas), *tsunami* (5 cargas) |',
    ],
    [
        /^\| Aire \| \*Caída.*$/m,
        '| Aire | *Caída de pluma* (0 cargas), *muro de viento* (1 carga), *ráfaga de viento* (2 cargas), ' +
            '*relámpago en cadena* (3 cargas) |',
    ],
    [
        /^\| Tierra \| \*Moldear.*$/m,
        '| Tierra | *Moldear la piedra* (2 cargas), *muro de piedra* (3 cargas), *piel pétrea* (3 cargas), ' +
            '*terremoto* (5 cargas) |',
    ],
];

export const corrected = (text) =>
    TEXTS.reduce((now, [wrong, right]) => now.replace(wrong, right), text);
