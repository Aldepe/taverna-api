/** The words of the document that have a name of their own in Taverna. */
export const ABILITIES = {
    Fuerza: 'STRENGTH',
    Destreza: 'DEXTERITY',
    Constitución: 'CONSTITUTION',
    Inteligencia: 'INTELLIGENCE',
    Sabiduría: 'WISDOM',
    Carisma: 'CHARISMA',
};
export const SKILLS = {
    Acrobacias: 'ACROBATICS',
    Atletismo: 'ATHLETICS',
    'Conocimiento arcano': 'ARCANA',
    Engaño: 'DECEPTION',
    Historia: 'HISTORY',
    Interpretación: 'PERFORMANCE',
    Intimidación: 'INTIMIDATION',
    Investigación: 'INVESTIGATION',
    'Juego de manos': 'SLEIGHT_OF_HAND',
    Medicina: 'MEDICINE',
    Naturaleza: 'NATURE',
    Percepción: 'PERCEPTION',
    Perspicacia: 'INSIGHT',
    Persuasión: 'PERSUASION',
    Religión: 'RELIGION',
    Sigilo: 'STEALTH',
    Supervivencia: 'SURVIVAL',
    'Trato con animales': 'ANIMAL_HANDLING',
};
const NUMBERS = { una: 1, dos: 2, tres: 3, cuatro: 4 };

/** The ones of these that a text names, in the order in which it does. */
export const namedIn = (text, words) =>
    Object.entries(words)
        .map(([word, key]) => [text.indexOf(word), key])
        .filter(([at]) => at >= 0)
        .sort(([one], [other]) => one - other)
        .map(([, key]) => key);

/** From "Elige dos: Atletismo, Intimidación..." and from "Elige tres cualesquiera". */
export function skillsToChoose(text) {
    const [, number] = /^Elige (\p{L}+)/u.exec(text);
    return { count: NUMBERS[number], from: namedIn(text, SKILLS) };
}
