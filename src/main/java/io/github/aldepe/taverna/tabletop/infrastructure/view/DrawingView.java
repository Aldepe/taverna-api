package io.github.aldepe.taverna.tabletop.infrastructure.view;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonInclude.Include;
import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.tabletop.domain.Colour;
import io.github.aldepe.taverna.tabletop.domain.Drawing;
import io.github.aldepe.taverna.tabletop.domain.DrawingKind;
import io.github.aldepe.taverna.tabletop.domain.Point;
import io.github.aldepe.taverna.tabletop.domain.Thickness;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema.RequiredMode;
import java.util.List;
import java.util.UUID;
import java.util.stream.IntStream;
import java.util.stream.Stream;

@JsonInclude(Include.NON_NULL)
public record DrawingView(
        @Schema(requiredMode = RequiredMode.REQUIRED) UUID id,

        @Schema(description = "Missing when the account has been deleted")
        UUID author,

        @Schema(requiredMode = RequiredMode.REQUIRED, enumAsRef = true)
        DrawingKind kind,

        @Schema(requiredMode = RequiredMode.REQUIRED, description = "An x, its y, the next x...")
        List<Double> points,

        @Schema(description = "Only in the texts") String words,

        @Schema(requiredMode = RequiredMode.REQUIRED, enumAsRef = true)
        Colour colour,

        @Schema(requiredMode = RequiredMode.REQUIRED, enumAsRef = true)
        Thickness thickness,

        @Schema(requiredMode = RequiredMode.REQUIRED) boolean filled,

        @Schema(requiredMode = RequiredMode.REQUIRED, description = "Only the DM sees it")
        boolean hidden) {

    public static DrawingView of(Drawing drawing) {
        return new DrawingView(
                drawing.id().value(),
                drawing.author().map(AccountId::value).orElse(null),
                drawing.kind(),
                drawing.points().stream()
                        .flatMap(point -> Stream.of(point.x(), point.y()))
                        .toList(),
                drawing.kind() == DrawingKind.TEXT ? drawing.words() : null,
                drawing.ink().colour(),
                drawing.ink().thickness(),
                drawing.ink().filled(),
                drawing.hidden());
    }

    /** The other way round. If a number is missing at the end, it is not a place. */
    public static List<Point> toPoints(List<Double> numbers) {
        return IntStream.range(0, (numbers.size() + 1) / 2)
                .mapToObj(i ->
                        new Point(numbers.get(2 * i), 2 * i + 1 < numbers.size() ? numbers.get(2 * i + 1) : Double.NaN))
                .toList();
    }
}
