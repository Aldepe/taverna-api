package io.github.aldepe.taverna.heroes.infrastructure.view;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonInclude.Include;
import io.github.aldepe.taverna.heroes.domain.Request.Asked;
import io.github.aldepe.taverna.heroes.domain.Request.Damage;
import io.github.aldepe.taverna.heroes.domain.SeenRequest;
import io.github.aldepe.taverna.rulebook.RollKind;
import io.github.aldepe.taverna.shared.CreatureId;
import io.github.aldepe.taverna.shared.RollId;
import io.github.aldepe.taverna.shared.TokenId;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema.RequiredMode;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

@JsonInclude(Include.NON_NULL)
@Schema(description = "Something that the DM has asked for, as whoever receives it can see it")
public record HeroRequestView(
        @Schema(requiredMode = RequiredMode.REQUIRED) UUID id,

        @Schema(requiredMode = RequiredMode.REQUIRED, description = "ABILITY, SKILL or SAVE")
        RollKind kind,

        @Schema(requiredMode = RequiredMode.REQUIRED, description = "Which one")
        String key,

        @Schema(description = "What for") String label,

        @Schema(requiredMode = RequiredMode.REQUIRED, description = "Only the DM is going to see what comes out")
        boolean blind,

        @Schema(requiredMode = RequiredMode.REQUIRED) Instant at,

        @Schema(requiredMode = RequiredMode.REQUIRED, description = "The characters who have not rolled yet")
        List<UUID> waiting,

        @Schema(description = "Only for the DM") WholeRequestView whole) {

    @JsonInclude(Include.NON_NULL)
    public record WholeRequestView(
            Integer difficulty,
            DamageView damage,
            @Schema(requiredMode = RequiredMode.REQUIRED) List<AskedView> asked) {}

    @JsonInclude(Include.NON_NULL)
    @Schema(description = "What happens to the ones who do not pass")
    public record DamageView(
            @Schema(description = "The roll that it comes from")
            UUID roll,

            @Schema(requiredMode = RequiredMode.REQUIRED) @Min(0) @Max(9999)
            int amount,

            @Size(max = 120) String type,

            @Schema(requiredMode = RequiredMode.REQUIRED, description = "The others get half of it")
            boolean half) {

        static DamageView of(Damage it) {
            return new DamageView(
                    it.roll().map(RollId::value).orElse(null),
                    it.amount(),
                    it.type().isEmpty() ? null : it.type(),
                    it.half());
        }

        public Damage toDamage() {
            return new Damage(
                    Optional.ofNullable(roll).map(RollId::new), amount, Objects.requireNonNullElse(type, ""), half);
        }
    }

    @JsonInclude(Include.NON_NULL)
    public record AskedView(
            @Schema(requiredMode = RequiredMode.REQUIRED) UUID creature,
            UUID token,
            @Schema(requiredMode = RequiredMode.REQUIRED) String name,
            @Schema(description = "Missing until they roll") Integer total,
            Integer natural,

            @Schema(description = "Missing until they roll, or when there is no difficulty")
            Boolean passed) {

        static AskedView of(Asked it, Optional<Integer> difficulty) {
            return new AskedView(
                    it.creature().value(),
                    it.token().map(TokenId::value).orElse(null),
                    it.name(),
                    it.result().map(result -> result.total()).orElse(null),
                    it.result().map(result -> result.natural()).orElse(null),
                    it.result()
                            .flatMap(result -> difficulty.map(number -> result.total() >= number))
                            .orElse(null));
        }
    }

    public static HeroRequestView of(SeenRequest it) {
        return new HeroRequestView(
                it.id(),
                it.kind(),
                it.key(),
                it.label().isEmpty() ? null : it.label(),
                it.blind(),
                it.at(),
                it.waiting().stream().map(CreatureId::value).toList(),
                it.whole()
                        .map(whole -> new WholeRequestView(
                                whole.difficulty().orElse(null),
                                whole.damage().map(DamageView::of).orElse(null),
                                whole.asked().stream()
                                        .map(each -> AskedView.of(each, whole.difficulty()))
                                        .toList()))
                        .orElse(null));
    }
}
