package io.github.aldepe.taverna.encounters.infrastructure.view;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonInclude.Include;
import io.github.aldepe.taverna.encounters.application.Prepared;
import io.github.aldepe.taverna.encounters.application.Prepared.PreparedEnemy;
import io.github.aldepe.taverna.encounters.domain.Spot;
import io.github.aldepe.taverna.platform.EmblemView;
import io.github.aldepe.taverna.shared.ImageId;
import io.github.aldepe.taverna.shared.PageId;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema.RequiredMode;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

@JsonInclude(Include.NON_NULL)
@Schema(description = "Who is in an encounter. Only for the DM")
public record EncounterView(
        @Schema(requiredMode = RequiredMode.REQUIRED) UUID page,

        @Schema(requiredMode = RequiredMode.REQUIRED, description = "How many they are going to be")
        int characters,

        @Schema(requiredMode = RequiredMode.REQUIRED) int level,

        @Schema(requiredMode = RequiredMode.REQUIRED, description = "Some monsters can do more in their own lair")
        boolean inLair,

        @Schema(requiredMode = RequiredMode.REQUIRED) List<EnemyView> enemies,

        @Schema(description = "When it went to the table for the last time")
        Instant begunAt) {

    @JsonInclude(Include.NON_NULL)
    @Schema(description = "One kind of enemy. The numbers are the ones of its monster until the DM writes others")
    public record EnemyView(
            @Schema(requiredMode = RequiredMode.REQUIRED) UUID id,
            @Schema(requiredMode = RequiredMode.REQUIRED) UUID monster,

            @Schema(requiredMode = RequiredMode.REQUIRED, description = "The one that this has in the catalogue")
            String monsterName,

            @Schema(description = "The page of the story, when it is somebody of it")
            UUID person,

            @Schema(requiredMode = RequiredMode.REQUIRED) String name,
            @Schema(requiredMode = RequiredMode.REQUIRED) int count,

            @Schema(description = "Only when the DM has changed it")
            Integer hitPoints,

            @Schema(description = "Only when the DM has changed it")
            Integer armorClass,

            @Schema(requiredMode = RequiredMode.REQUIRED) int monsterHitPoints,
            @Schema(requiredMode = RequiredMode.REQUIRED) int monsterArmorClass,
            @Schema(requiredMode = RequiredMode.REQUIRED) String challenge,

            @Schema(requiredMode = RequiredMode.REQUIRED, description = "Of each one of them, in this place")
            int experience,

            @Schema(requiredMode = RequiredMode.REQUIRED, description = "How many squares it takes up on each side")
            double size,

            @Schema(requiredMode = RequiredMode.REQUIRED) EmblemView emblem,
            @Schema(description = "In place of the drawing") UUID face,

            @Schema(requiredMode = RequiredMode.REQUIRED, description = "Where some of them wait on the map")
            List<SpotView> spots) {}

    @Schema(description = "The centre of a token, in pixels of the image of the map")
    public record SpotView(
            @Schema(requiredMode = RequiredMode.REQUIRED) double x,
            @Schema(requiredMode = RequiredMode.REQUIRED) double y) {

        public Spot toSpot() {
            return new Spot(x, y);
        }
    }

    public static EncounterView of(Prepared prepared) {
        var encounter = prepared.encounter();
        return new EncounterView(
                encounter.page().value(),
                encounter.party().characters(),
                encounter.party().level(),
                encounter.inLair(),
                prepared.enemies().stream()
                        .map(enemy -> of(enemy, encounter.inLair()))
                        .toList(),
                encounter.begunAt().orElse(null));
    }

    private static EnemyView of(PreparedEnemy it, boolean inLair) {
        var enemy = it.enemy();
        var fighter = it.fighter();
        return new EnemyView(
                enemy.id().value(),
                enemy.monster().value(),
                fighter.card().name(),
                enemy.person().map(PageId::value).orElse(null),
                enemy.name(),
                enemy.count(),
                enemy.hitPoints().orElse(null),
                enemy.armorClass().orElse(null),
                fighter.hitPoints(),
                fighter.armorClass(),
                fighter.challenge(),
                inLair ? fighter.experienceInLair() : fighter.experience(),
                fighter.size(),
                EmblemView.of(fighter.card().emblem().orElseThrow()),
                it.face().map(ImageId::value).orElse(null),
                enemy.spots().stream()
                        .map(spot -> new SpotView(spot.x(), spot.y()))
                        .toList());
    }
}
