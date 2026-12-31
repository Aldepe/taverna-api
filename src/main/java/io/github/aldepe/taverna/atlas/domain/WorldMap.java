package io.github.aldepe.taverna.atlas.domain;

import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.shared.ImageId;
import io.github.aldepe.taverna.shared.Mesh;
import io.github.aldepe.taverna.shared.PageId;
import io.github.aldepe.taverna.shared.RefusedException;
import io.github.aldepe.taverna.shared.Texts;
import java.time.Instant;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * A map to know where things are, and not to fight on it. It can be the one of the whole world, or the one of a place that
 * is on another map. The players do not see it until the DM shows it. The kilometres are the ones from one side to the
 * other.
 */
public record WorldMap(
        WorldMapId id,
        CampaignId campaign,
        String name,
        ImageId image,
        int width,
        int height,
        Optional<PageId> place,
        Optional<Double> kilometres,
        boolean shown,
        Optional<Explored> explored,
        Instant createdAt,
        int version) {

    public static final int MAX_NAME_LENGTH = 80;
    private static final double AROUND_THE_WORLD = 100_000;

    public WorldMap {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(campaign, "campaign");
        Objects.requireNonNull(image, "image");
        Objects.requireNonNull(place, "place");
        Objects.requireNonNull(kilometres, "kilometres");
        Objects.requireNonNull(explored, "explored");
        Objects.requireNonNull(createdAt, "createdAt");
        name = Texts.name(name, MAX_NAME_LENGTH, AtlasProblem.WORLD_MAP_NAME_NOT_VALID);
        if (kilometres.filter(it -> !(it > 0 && it <= AROUND_THE_WORLD)).isPresent()) {
            throw new RefusedException(AtlasProblem.KILOMETRES_NOT_VALID);
        }
    }

    /** Only the DM knows about it yet. */
    public static WorldMap createdAt(
            Instant now,
            CampaignId campaign,
            String name,
            ImageId image,
            int width,
            int height,
            Optional<PageId> place) {
        return new WorldMap(
                new WorldMapId(UUID.randomUUID()),
                campaign,
                name,
                image,
                width,
                height,
                place,
                Optional.empty(),
                false,
                Optional.empty(),
                now,
                0);
    }

    /** The version is the one that was on the screen of whoever has written this. */
    public WorldMap edited(
            String newName,
            Optional<PageId> newPlace,
            Optional<Double> newKilometres,
            boolean nowShown,
            int versionTheySaw) {
        if (versionTheySaw != version) {
            throw new RefusedException(AtlasProblem.WORLD_MAP_CHANGED);
        }
        return new WorldMap(
                id,
                campaign,
                newName,
                image,
                width,
                height,
                newPlace,
                newKilometres,
                nowShown,
                explored,
                createdAt,
                version + 1);
    }

    public WorldMap exploring(Optional<Explored> now) {
        return new WorldMap(
                id, campaign, name, image, width, height, place, kilometres, shown, now, createdAt, version);
    }

    /** How far the group sees is something of the DM, and so is that something has changed when it does not show. */
    WorldMap forThePlayers(Optional<PageId> placeTheyKnow) {
        return new WorldMap(
                id,
                campaign,
                name,
                image,
                width,
                height,
                placeTheyKnow,
                kilometres,
                shown,
                explored.map(it -> it.reaching(0)),
                createdAt,
                0);
    }

    /** To say which parts of it are known. */
    public Mesh mesh() {
        return Mesh.over(width, height);
    }

    /** Nothing falls off the map: what goes out stays at the edge. */
    public Spot inside(Spot spot) {
        return new Spot(Math.clamp(spot.x(), 0, width), Math.clamp(spot.y(), 0, height));
    }
}
