package io.github.aldepe.taverna.status.infrastructure.rest;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonInclude.Include;
import io.github.aldepe.taverna.live.WhoIsHere.Comfort;
import io.github.aldepe.taverna.live.WhoIsHere.Visitor;
import io.github.aldepe.taverna.status.application.ReadDetails.Details;
import io.github.aldepe.taverna.status.domain.Fall;
import io.github.aldepe.taverna.status.domain.Gauges;
import io.github.aldepe.taverna.status.domain.Outside;
import io.github.aldepe.taverna.status.domain.Pulse;
import io.github.aldepe.taverna.status.domain.Speed;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema.RequiredMode;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@JsonInclude(Include.NON_NULL)
record StatusDetailsResponse(
        @Schema(requiredMode = RequiredMode.REQUIRED) GaugesResponse now,

        @Schema(requiredMode = RequiredMode.REQUIRED, description = "Every five minutes of the last day")
        List<PulseResponse> lastDay,

        @Schema(requiredMode = RequiredMode.REQUIRED, description = "Whoever has a campaign open, once for each device")
        List<VisitorResponse> people,

        @Schema(
                requiredMode = RequiredMode.REQUIRED,
                description = "The times that it closed by itself in the last month, the newest first")
        List<FallResponse> falls,

        @Schema(description = "Only when it is open to the Internet and it has already been tried")
        OutsideResponse outside) {

    static StatusDetailsResponse of(Details details) {
        return new StatusDetailsResponse(
                GaugesResponse.of(details.now()),
                details.lastDay().stream().map(PulseResponse::of).toList(),
                details.people().stream()
                        .map(it -> VisitorResponse.of(it, details.names().get(it.account())))
                        .toList(),
                details.falls().stream().map(FallResponse::of).toList(),
                details.outside().map(OutsideResponse::of).orElse(null));
    }

    @Schema(description = "How long the answers take, in milliseconds")
    record SpeedResponse(
            @Schema(requiredMode = RequiredMode.REQUIRED) int answers,

            @Schema(requiredMode = RequiredMode.REQUIRED, description = "Half of them take less")
            double half,

            @Schema(requiredMode = RequiredMode.REQUIRED, description = "95 of each 100 take less")
            double most,

            @Schema(requiredMode = RequiredMode.REQUIRED, description = "99 of each 100 take less")
            double slow) {

        static SpeedResponse of(Speed speed) {
            return new SpeedResponse(speed.answers(), speed.half(), speed.most(), speed.slow());
        }
    }

    @Schema(description = "The sizes are in bytes, and the times in milliseconds")
    record GaugesResponse(
            @Schema(requiredMode = RequiredMode.REQUIRED) SpeedResponse speed,

            @Schema(requiredMode = RequiredMode.REQUIRED, description = "How much of the PC it uses, of each hundred")
            double processor,

            @Schema(requiredMode = RequiredMode.REQUIRED) long memory,
            @Schema(requiredMode = RequiredMode.REQUIRED) long mostMemory,
            @Schema(requiredMode = RequiredMode.REQUIRED) long freeDisk,
            @Schema(requiredMode = RequiredMode.REQUIRED) long wholeDisk,

            @Schema(requiredMode = RequiredMode.REQUIRED, description = "What the database takes to answer")
            double database,

            @Schema(requiredMode = RequiredMode.REQUIRED) long databaseSize) {

        static GaugesResponse of(Gauges gauges) {
            return new GaugesResponse(
                    SpeedResponse.of(gauges.speed()),
                    gauges.processor(),
                    gauges.memory(),
                    gauges.mostMemory(),
                    gauges.freeDisk(),
                    gauges.wholeDisk(),
                    gauges.database(),
                    gauges.databaseSize());
        }
    }

    record PulseResponse(
            @Schema(requiredMode = RequiredMode.REQUIRED) Instant at,
            @Schema(requiredMode = RequiredMode.REQUIRED) SpeedResponse speed,
            @Schema(requiredMode = RequiredMode.REQUIRED) int here,

            @Schema(
                    requiredMode = RequiredMode.REQUIRED,
                    description = "What the tables were told since the one before")
            int messages,

            @Schema(requiredMode = RequiredMode.REQUIRED) int failures) {

        static PulseResponse of(Pulse pulse) {
            return new PulseResponse(
                    pulse.at(), SpeedResponse.of(pulse.speed()), pulse.here(), pulse.messages(), pulse.failures());
        }
    }

    @JsonInclude(Include.NON_NULL)
    record VisitorResponse(
            @Schema(requiredMode = RequiredMode.REQUIRED) UUID account,
            @Schema(requiredMode = RequiredMode.REQUIRED) String name,

            @Schema(requiredMode = RequiredMode.REQUIRED, description = "What it says about itself")
            String browser,

            @Schema(description = "How many pictures of the map they see in each second. Only at a table")
            Integer frames,

            @Schema(description = "What takes an answer to get to them, in milliseconds")
            Integer delay) {

        static VisitorResponse of(Visitor visitor, String name) {
            return new VisitorResponse(
                    visitor.account().value(),
                    Optional.ofNullable(name).orElse(""),
                    visitor.browser(),
                    visitor.comfort().flatMap(Comfort::frames).orElse(null),
                    visitor.comfort().map(Comfort::delay).orElse(null));
        }
    }

    record FallResponse(
            @Schema(requiredMode = RequiredMode.REQUIRED, description = "The last time that it was seen working")
            Instant at,

            @Schema(requiredMode = RequiredMode.REQUIRED) Instant backAt) {

        static FallResponse of(Fall fall) {
            return new FallResponse(fall.at(), fall.backAt());
        }
    }

    @JsonInclude(Include.NON_NULL)
    record OutsideResponse(
            @Schema(requiredMode = RequiredMode.REQUIRED) Instant at,

            @Schema(description = "What it took to answer, or nothing when nobody can come in")
            Integer milliseconds) {

        static OutsideResponse of(Outside outside) {
            return new OutsideResponse(
                    outside.at(), outside.isOpen() ? outside.milliseconds().getAsInt() : null);
        }
    }
}
