package io.github.aldepe.taverna.tabletop.infrastructure.persistence;

import static java.util.stream.Collectors.toMap;

import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.Area;
import io.github.aldepe.taverna.shared.MapId;
import io.github.aldepe.taverna.shared.Mesh;
import io.github.aldepe.taverna.tabletop.domain.Fog;
import io.github.aldepe.taverna.tabletop.domain.Fog.Eyes;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.MapKeyColumn;
import jakarta.persistence.Table;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/** The changes of a campaign wait for each other, so nobody else can be saving the same one. */
@Entity
@Table(name = "fog")
class FogEntity {

    private static final byte[] NOTHING = {};

    @Id
    @Column(name = "map_id")
    private UUID mapId;

    @Column(nullable = false, updatable = false)
    private int width;

    @Column(nullable = false, updatable = false)
    private int height;

    @Column(nullable = false)
    private byte[] opened;

    @ElementCollection
    @CollectionTable(name = "fog_aside", joinColumns = @JoinColumn(name = "map_id"))
    @MapKeyColumn(name = "account_id")
    @Column(name = "opened", nullable = false)
    private Map<UUID, byte[]> asides = new HashMap<>();

    @Column(nullable = false)
    private boolean eyes;

    @Column(nullable = false)
    private boolean dark;

    @Column(name = "in_sight", nullable = false)
    private byte[] inSight;

    @Column(nullable = false)
    private byte[] known;

    /** For Hibernate. */
    protected FogEntity() {}

    FogEntity(MapId map, Mesh mesh) {
        this.mapId = map.value();
        this.width = mesh.width();
        this.height = mesh.height();
    }

    void edit(Fog fog) {
        this.opened = fog.open().toBytes();
        this.eyes = fog.eyes().isPresent();
        this.dark = fog.eyes().filter(Eyes::dark).isPresent();
        this.inSight = fog.eyes().map(it -> it.now().toBytes()).orElse(NOTHING);
        this.known = fog.eyes().map(it -> it.known().toBytes()).orElse(NOTHING);
        var areas = fog.asides().entrySet().stream()
                .collect(toMap(
                        aside -> aside.getKey().value(),
                        aside -> aside.getValue().toBytes()));
        asides.keySet().retainAll(areas.keySet());
        asides.putAll(areas);
    }

    Fog toFog() {
        var mesh = Mesh.over(width, height);
        return new Fog(
                Area.of(mesh, opened),
                asides.entrySet().stream()
                        .collect(toMap(
                                aside -> new AccountId(aside.getKey()), aside -> Area.of(mesh, aside.getValue()))),
                eyes ? Optional.of(new Eyes(dark, Area.of(mesh, inSight), Area.of(mesh, known))) : Optional.empty());
    }
}
