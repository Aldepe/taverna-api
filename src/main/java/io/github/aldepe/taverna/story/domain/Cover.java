package io.github.aldepe.taverna.story.domain;

import io.github.aldepe.taverna.shared.MapId;
import io.github.aldepe.taverna.shared.RefusedException;
import io.github.aldepe.taverna.shared.Texts;
import java.time.LocalDate;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.TreeMap;

/**
 * What the DM says about a page before its pieces. The players can know it by another title, and until then it is the
 * same one. The tags are only for the DM, because one of them can be "traitor".
 */
public record Cover(
        String title,
        String playersTitle,
        List<String> tags,
        Optional<PageStatus> status,
        Optional<MapId> map,
        Optional<Weather> weather,
        Optional<LocalDate> heldOn,
        Focus focus) {

    public static final int MAX_TITLE_LENGTH = 120;
    public static final int MAX_TAGS = 12;
    public static final int MAX_TAG_LENGTH = 30;

    public Cover {
        Objects.requireNonNull(status, "status");
        Objects.requireNonNull(map, "map");
        Objects.requireNonNull(weather, "weather");
        Objects.requireNonNull(heldOn, "heldOn");
        Objects.requireNonNull(focus, "focus");
        title = Texts.name(title, MAX_TITLE_LENGTH, StoryProblem.PAGE_TITLE_NOT_VALID);
        playersTitle = playersTitle.isBlank()
                ? ""
                : Texts.name(playersTitle, MAX_TITLE_LENGTH, StoryProblem.PAGE_TITLE_NOT_VALID);
        tags = cleaned(tags);
    }

    static Cover of(PageKind kind, String title) {
        return new Cover(
                title,
                "",
                List.of(),
                PageStatus.atTheBeginningOf(kind),
                Optional.empty(),
                Optional.of(Weather.DUST).filter(dust -> kind == PageKind.SCENE),
                Optional.empty(),
                Focus.MIDDLE);
    }

    public Cover with(PageStatus newStatus) {
        return new Cover(title, playersTitle, tags, Optional.of(newStatus), map, weather, heldOn, focus);
    }

    public String titleForThePlayers() {
        return playersTitle.isEmpty() ? title : playersTitle;
    }

    void mustFit(PageKind kind) {
        var isAScene = kind == PageKind.SCENE;
        var fits = PageStatus.atTheBeginningOf(kind).isPresent() == status.isPresent()
                && status.filter(it -> !it.fits(kind)).isEmpty()
                && (kind.hasAMap() || map.isEmpty())
                && isAScene == weather.isPresent()
                && (kind == PageKind.SESSION || heldOn.isEmpty());
        if (!fits) {
            throw new RefusedException(StoryProblem.PAGE_NOT_VALID);
        }
    }

    /** "Villain" and "villain" are the same one. */
    private static List<String> cleaned(List<String> tags) {
        var once = new TreeMap<String, String>();
        for (var tag : tags) {
            var clean = Texts.name(tag, MAX_TAG_LENGTH, StoryProblem.TAGS_NOT_VALID);
            once.putIfAbsent(clean.toLowerCase(Locale.ROOT), clean);
        }
        if (once.size() > MAX_TAGS) {
            throw new RefusedException(StoryProblem.TAGS_NOT_VALID);
        }
        return List.copyOf(once.values());
    }
}
