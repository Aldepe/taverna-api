package io.github.aldepe.taverna.tabletop.domain;

import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.shared.ImageId;
import io.github.aldepe.taverna.shared.MapId;
import io.github.aldepe.taverna.shared.Texts;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/** A map to play on. The version changes each time it is saved, to notice when two people edit it at once. */
public record BattleMap(
        MapId id,
        CampaignId campaign,
        String name,
        ImageId image,
        int width,
        int height,
        Grid grid,
        Instant createdAt,
        int version) {

    public static final int MAX_NAME_LENGTH = 80;

    public BattleMap {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(campaign, "campaign");
        Objects.requireNonNull(image, "image");
        Objects.requireNonNull(grid, "grid");
        Objects.requireNonNull(createdAt, "createdAt");
        name = Texts.name(name, MAX_NAME_LENGTH, TabletopProblem.MAP_NAME_NOT_VALID);
    }

    public static BattleMap createdAt(
            Instant now, CampaignId campaign, String name, ImageId image, int width, int height, Grid grid) {
        return new BattleMap(new MapId(UUID.randomUUID()), campaign, name, image, width, height, grid, now, 0);
    }

    /** The version is the one that was on the screen of whoever edited it. */
    public BattleMap edited(String newName, Grid newGrid, int editedVersion) {
        return new BattleMap(id, campaign, newName, image, width, height, newGrid, createdAt, editedVersion);
    }

    /** Nothing falls off the map: what goes out stays at the edge. */
    public Point inside(Point place) {
        return new Point(Math.clamp(place.x(), 0, width), Math.clamp(place.y(), 0, height));
    }
}
