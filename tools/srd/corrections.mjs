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
