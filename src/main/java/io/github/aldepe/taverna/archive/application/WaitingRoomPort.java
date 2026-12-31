package io.github.aldepe.taverna.archive.application;

import io.github.aldepe.taverna.shared.AccountId;
import java.io.InputStream;
import java.nio.file.Path;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;

/**
 * Where the files wait for whoever has asked for them, or has sent them. Each person has at most one, and nobody can see
 * the ones of the others.
 */
public interface WaitingRoomPort {

    record Waiting(Path path, long bytes) {}

    /** If whoever writes it does not finish, it is not there. The one that this person had before goes away. */
    <T> T make(AccountId who, UUID file, Function<Path, T> writing);

    /** Refuses when it is too big, or when it would fill the disk. */
    void receive(AccountId who, UUID file, InputStream content);

    Optional<Waiting> find(AccountId who, UUID file);

    void forget(AccountId who, UUID file);

    void forgetTheOnesBefore(Instant when);

    /** Refuses when after this there would be too little left for everything else. */
    void mustHaveRoomFor(long bytes);
}
