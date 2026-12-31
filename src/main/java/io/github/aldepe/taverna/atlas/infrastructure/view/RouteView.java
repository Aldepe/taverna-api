package io.github.aldepe.taverna.atlas.infrastructure.view;

import io.github.aldepe.taverna.atlas.domain.Route;
import io.github.aldepe.taverna.atlas.domain.Spot;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema.RequiredMode;
import java.util.List;
import java.util.UUID;
import java.util.stream.IntStream;
import java.util.stream.Stream;

public record RouteView(
        @Schema(requiredMode = RequiredMode.REQUIRED) UUID id,
        @Schema(requiredMode = RequiredMode.REQUIRED) UUID from,
        @Schema(requiredMode = RequiredMode.REQUIRED) UUID to,

        @Schema(requiredMode = RequiredMode.REQUIRED, description = SPOTS)
        List<Double> bends,

        @Schema(requiredMode = RequiredMode.REQUIRED, enumAsRef = true)
        Route.Surface surface) {

    public static final String SPOTS = "An x, its y, the next x...";

    public static RouteView of(Route route) {
        return new RouteView(
                route.id().value(),
                route.from().value(),
                route.to().value(),
                numbersOf(route.bends()),
                route.surface());
    }

    public static List<Double> numbersOf(List<Spot> spots) {
        return spots.stream().flatMap(spot -> Stream.of(spot.x(), spot.y())).toList();
    }

    /** The other way round. If a number is missing at the end, it is not a place. */
    public static List<Spot> toSpots(List<Double> numbers) {
        return IntStream.range(0, (numbers.size() + 1) / 2)
                .mapToObj(i ->
                        new Spot(numbers.get(2 * i), 2 * i + 1 < numbers.size() ? numbers.get(2 * i + 1) : Double.NaN))
                .toList();
    }
}
