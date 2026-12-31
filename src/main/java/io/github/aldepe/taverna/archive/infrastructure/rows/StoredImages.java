package io.github.aldepe.taverna.archive.infrastructure.rows;

import io.github.aldepe.taverna.archive.domain.Parcel;
import io.github.aldepe.taverna.images.ImageFiles.Stored;
import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.shared.ImageId;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** Reads the rows of the images, to know where their files are. */
final class StoredImages {

    private static final String TABLE = "image";
    private static final String OF_A_TOKEN = "TOKEN";

    private StoredImages() {}

    static List<Stored> in(Parcel parcel, JsonMapper mapper) {
        return in(parcel.of(TABLE), mapper);
    }

    /** @param rows the ones of the table of the images, each one as a JSON object */
    static List<Stored> in(Collection<?> rows, JsonMapper mapper) {
        return rows.stream()
                .map(row -> mapper.readTree(row.toString()))
                .map(StoredImages::toStored)
                .toList();
    }

    private static Stored toStored(JsonNode row) {
        return new Stored(
                new ImageId(UUID.fromString(row.get("id").asString())),
                idIn(row, "campaign_id").map(CampaignId::new),
                idIn(row, "account_id").map(AccountId::new),
                !row.get("kind").asString().equals(OF_A_TOKEN),
                // Before 0.9.0 no image was in pieces, and nobody said it.
                row.has("cut") && row.get("cut").asBoolean(),
                row.get("width").asInt(),
                row.get("height").asInt());
    }

    private static Optional<UUID> idIn(JsonNode row, String column) {
        return Optional.ofNullable(row.get(column))
                .filter(value -> !value.isNull())
                .map(JsonNode::asString)
                .map(UUID::fromString);
    }
}
