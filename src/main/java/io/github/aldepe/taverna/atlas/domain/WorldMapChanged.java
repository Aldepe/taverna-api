package io.github.aldepe.taverna.atlas.domain;

import io.github.aldepe.taverna.atlas.domain.AtlasNews.WorldMapGone;
import io.github.aldepe.taverna.atlas.domain.AtlasNews.WorldMapNews;
import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.shared.Viewer;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Function;

/**
 * A map before something happened to it, and after. For each person it is the difference between what they saw and what
 * they see, so there is nothing to think about when somebody uncovers a corner and there was a city under it.
 */
public record WorldMapChanged(
        CampaignId campaign,
        WorldMapId id,
        Optional<OpenWorldMap> before,
        Optional<OpenWorldMap> after,
        List<Spot> way) {

    private static final Viewed NOTHING = new Viewed(Optional.empty(), List.of(), List.of(), Optional.empty());

    public WorldMapChanged {
        Objects.requireNonNull(campaign, "campaign");
        Objects.requireNonNull(id, "id");
        way = List.copyOf(way);
    }

    private record Viewed(Optional<WorldMap> map, List<Pin> pins, List<Route> routes, Optional<Banner> banner) {
        static Viewed of(SeenWorldMap seen) {
            return new Viewed(Optional.of(seen.map()), seen.pins(), seen.routes(), seen.banner());
        }
    }

    public Optional<AtlasNews> seenBy(Viewer viewer) {
        var old = before.flatMap(it -> it.seenBy(viewer)).map(Viewed::of);
        var now = after.flatMap(it -> it.seenBy(viewer)).map(Viewed::of);
        if (now.isEmpty()) {
            return old.map(it -> new WorldMapGone(id));
        }
        var news = difference(old.orElse(NOTHING), now.get());
        return Optional.<AtlasNews>of(news).filter(it -> !news.isNothing());
    }

    private WorldMapNews difference(Viewed old, Viewed now) {
        var moved = !now.banner().equals(old.banner());
        return new WorldMapNews(
                id,
                now.map().filter(it -> !now.map().equals(old.map())),
                newIn(now.pins(), old.pins()),
                goneFrom(old.pins(), now.pins(), Pin::place),
                newIn(now.routes(), old.routes()),
                goneFrom(old.routes(), now.routes(), Route::id),
                now.banner().filter(it -> moved),
                moved && now.banner().isEmpty(),
                moved ? way : List.of());
    }

    private static <T> List<T> newIn(List<T> now, Collection<T> old) {
        var known = new HashSet<>(old);
        return now.stream().filter(it -> !known.contains(it)).toList();
    }

    private static <T, K> List<K> goneFrom(List<T> old, List<T> now, Function<T, K> key) {
        var left = new HashSet<>(now.stream().map(key).toList());
        return old.stream().map(key).filter(it -> !left.contains(it)).toList();
    }
}
