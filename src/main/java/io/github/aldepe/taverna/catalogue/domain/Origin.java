package io.github.aldepe.taverna.catalogue.domain;

import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.EntryId;
import io.github.aldepe.taverna.shared.ImageId;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/** Where an entry comes from: something that was published, or somebody who is using the application. */
public sealed interface Origin {

    enum EntryLanguage {
        SPANISH,
        ENGLISH
    }

    /**
     * It is never changed here. It can also stand for other ones that there are in the public API, which has one for each
     * form of a vampire.
     */
    record Published(
            SourceId from,
            String originalId,
            Set<String> covers,
            String ruleset,
            String version,
            EntryLanguage language,
            String licence,
            Optional<Integer> page,
            Instant syncedAt)
            implements Origin {

        public Published {
            Objects.requireNonNull(from, "from");
            Objects.requireNonNull(originalId, "originalId");
            Objects.requireNonNull(ruleset, "ruleset");
            Objects.requireNonNull(version, "version");
            Objects.requireNonNull(language, "language");
            Objects.requireNonNull(licence, "licence");
            Objects.requireNonNull(page, "page");
            Objects.requireNonNull(syncedAt, "syncedAt");
            covers = Set.copyOf(covers);
        }

        public EntrySource source() {
            return from.source();
        }

        /** The same one in every installation, so that a copy of a campaign still finds its monsters in another one. */
        public static EntryId idFor(EntrySource source, EntryKind kind, String originalId) {
            var name = source + "/" + kind + "/" + originalId;
            return new EntryId(UUID.nameUUIDFromBytes(name.getBytes(StandardCharsets.UTF_8)));
        }

        public EntryId idFor(EntryKind kind) {
            return idFor(from.source(), kind, originalId);
        }
    }

    /**
     * It belongs to an account, and it is in all the campaigns that this person directs. The version changes each time
     * that it is written. With a face, it takes the place of the drawing.
     */
    record Own(AccountId owner, Optional<EntryId> basedOn, Optional<ImageId> face, int version) implements Origin {

        public Own {
            Objects.requireNonNull(owner, "owner");
            Objects.requireNonNull(basedOn, "basedOn");
            Objects.requireNonNull(face, "face");
        }
    }
}
