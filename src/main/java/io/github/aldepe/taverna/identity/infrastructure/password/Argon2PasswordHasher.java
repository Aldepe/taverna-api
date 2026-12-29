package io.github.aldepe.taverna.identity.infrastructure.password;

import io.github.aldepe.taverna.identity.application.PasswordHasherPort;
import java.text.Normalizer;
import java.text.Normalizer.Form;
import java.util.concurrent.Semaphore;
import java.util.function.Supplier;
import org.springframework.security.crypto.argon2.Argon2PasswordEncoder;
import org.springframework.stereotype.Component;

/** Argon2id with the values that OWASP recommends. Each hash says how it was made, so they can change some day. */
@Component
class Argon2PasswordHasher implements PasswordHasherPort {

    private static final int SALT_BYTES = 16;
    private static final int HASH_BYTES = 32;
    private static final int THREADS = 1;
    private static final int MEMORY_KB = 19 * 1024;
    private static final int ROUNDS = 2;

    private final Argon2PasswordEncoder encoder =
            new Argon2PasswordEncoder(SALT_BYTES, HASH_BYTES, THREADS, MEMORY_KB, ROUNDS);

    /** Each one needs a lot of memory on purpose. Without a limit, many at once would leave the server without any. */
    private final Semaphore turns = new Semaphore(4);

    @Override
    public String hash(String password) {
        return inTurn(() -> encoder.encode(normalize(password)));
    }

    @Override
    public boolean matches(String password, String hash) {
        return inTurn(() -> encoder.matches(normalize(password), hash));
    }

    private <T> T inTurn(Supplier<T> work) {
        turns.acquireUninterruptibly();
        try {
            return work.get();
        } finally {
            turns.release();
        }
    }

    /** The same letter with an accent can be written in two ways, depending on the keyboard. */
    private static String normalize(String password) {
        return Normalizer.normalize(password, Form.NFKC);
    }
}
