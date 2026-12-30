package io.github.aldepe.taverna.heroes.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class ToolboxTest {

    @ParameterizedTest
    @CsvSource(
            delimiter = '|',
            value = {
                "''                                                        |                                     | 0 | ''",
                "Herramientas de ladrón                                    | Herramientas de ladrón              | 0 | ''",
                "suministros de calígrafo                                  | Suministros de calígrafo            | 0 | ''",
                "elige un tipo de juego (consulta el capítulo “Equipo”)    |                                     | 1 | GAME",
                "Elige tres instrumentos musicales (consulta el capítulo “Equipo”) |                             | 3 | INSTRUMENT",
                "Un instrumento musical                                    |                                     | 1 | INSTRUMENT",
                "Elige un tipo de herramientas de artesano o instrumento musical |                               | 1 | ARTISAN;INSTRUMENT",
                "Disguise kit, forgery kit.                                | Disguise kit;Forgery kit            | 0 | ''",
                "One type of gaming set, thieves' tools                    | Thieves' tools                      | 1 | GAME",
                "One type of gaming set, one musical instrument            |                                     | 2 | GAME;INSTRUMENT",
                "Your choice of one from Thieves’ Tools, Forgery Kit, or Disguise Kit |                          | 1 | ''",
                "Either one type of artisan’s tools, musical instrument, or vehicle. |                           | 1 | ARTISAN;INSTRUMENT;VEHICLE",
                "Navigator's tools, vehicles (water)                       | Navigator's tools;Vehicles (water)  | 0 | ''",
                "Two of your choice                                        |                                     | 2 | ''",
                "No additional tool proficiencies                          |                                     | 0 | ''"
            })
    void aSentenceSaysWhatTheyKnowAndWhatTheyChoose(String text, String known, int toChoose, String kinds) {
        var box = Toolbox.in(text);

        assertThat(box.known()).isEqualTo(listed(known));
        assertThat(box.toChoose()).isEqualTo(toChoose);
        assertThat(box.kinds()).isEqualTo(listed(kinds));
    }

    private static List<String> listed(String some) {
        return some == null || some.isBlank() ? List.of() : List.of(some.split(";"));
    }
}
