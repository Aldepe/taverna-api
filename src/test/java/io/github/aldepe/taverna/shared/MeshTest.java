package io.github.aldepe.taverna.shared;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class MeshTest {

    @ParameterizedTest
    @CsvSource({"40, 24, 4", "2048, 1024, 4", "2049, 1024, 8", "8192, 8192, 16", "262144, 1, 512"})
    void theBiggerTheImageTheBiggerItsCells(int width, int height, int cell) {
        assertThat(Mesh.over(width, height)).isEqualTo(new Mesh(width, height, cell));
    }

    /** It never ended with this one, and anybody can write it in a file with a campaign. */
    @ParameterizedTest
    @CsvSource({"2147483647, 24", "24, 2147483647", "262145, 1", "0, 24", "-5, 24"})
    @Timeout(5)
    void anImageThatCannotBeHasNone(int width, int height) {
        assertThatIllegalArgumentException().isThrownBy(() -> Mesh.over(width, height));
    }

    @Test
    void aMeshNeverHasMoreCellsThanTheyCanBeCounted() {
        assertThatIllegalArgumentException().isThrownBy(() -> new Mesh(8192, 8192, 4));
    }
}
