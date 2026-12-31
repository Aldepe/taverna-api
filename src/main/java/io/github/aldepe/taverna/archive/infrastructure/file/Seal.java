package io.github.aldepe.taverna.archive.infrastructure.file;

import java.security.GeneralSecurityException;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import javax.crypto.KeyGenerator;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

/**
 * What this Taverna puts on the files that it writes. Only it knows how to do it, so a file with the right one has not been
 * written, or changed, by anybody else. The secret is in the database, and so it goes with the copies.
 */
@Component
class Seal {

    private static final String ALGORITHM = "HmacSHA256";

    private final JdbcClient database;

    Seal(JdbcClient database) {
        this.database = database;
    }

    String of(byte[] content) {
        try {
            var mac = Mac.getInstance(ALGORITHM);
            mac.init(new SecretKeySpec(secret(), ALGORITHM));
            return HexFormat.of().formatHex(mac.doFinal(content));
        } catch (GeneralSecurityException impossible) {
            throw new IllegalStateException("Every Java has " + ALGORITHM, impossible);
        }
    }

    /** The first time that it is needed, it is made. */
    private byte[] secret() throws NoSuchAlgorithmException {
        var random = KeyGenerator.getInstance(ALGORITHM).generateKey().getEncoded();
        database.sql("insert into archive_seal (secret) values (:secret) on conflict do nothing")
                .param("secret", random)
                .update();
        return database.sql("select secret from archive_seal")
                .query(byte[].class)
                .single();
    }
}
