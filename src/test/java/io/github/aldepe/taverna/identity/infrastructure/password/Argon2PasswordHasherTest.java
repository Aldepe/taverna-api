package io.github.aldepe.taverna.identity.infrastructure.password;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class Argon2PasswordHasherTest {

    private final Argon2PasswordHasher passwords = new Argon2PasswordHasher();

    @Test
    void usesArgon2idWithTheMemoryAndRoundsThatOwaspRecommends() {
        assertThat(passwords.hash("tres tristes trasgos")).startsWith("$argon2id$v=19$m=19456,t=2,p=1$");
    }

    @Test
    void theSamePasswordNeverHasTheSameHash() {
        assertThat(passwords.hash("tres tristes trasgos")).isNotEqualTo(passwords.hash("tres tristes trasgos"));
    }

    @Test
    void anAccentCanBeWrittenInTwoWays() {
        var oneCharacter = "dragón cojo";
        var letterAndAccent = "drago\u0301n cojo";

        assertThat(passwords.matches(letterAndAccent, passwords.hash(oneCharacter)))
                .isTrue();
        assertThat(passwords.matches("dragon cojo", passwords.hash(oneCharacter)))
                .isFalse();
    }
}
