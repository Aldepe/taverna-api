package io.github.aldepe.taverna.heroes.infrastructure.live;

import com.fasterxml.jackson.annotation.JsonSubTypes;
import com.fasterxml.jackson.annotation.JsonSubTypes.Type;
import com.fasterxml.jackson.annotation.JsonTypeInfo;
import io.github.aldepe.taverna.heroes.domain.HeroEvent.CompanionGone;
import io.github.aldepe.taverna.heroes.domain.HeroEvent.GiftGiven;
import io.github.aldepe.taverna.heroes.domain.HeroEvent.HeroGone;
import io.github.aldepe.taverna.heroes.domain.HeroEvent.PartyLevelChanged;
import io.github.aldepe.taverna.heroes.domain.HeroNews;
import io.github.aldepe.taverna.heroes.domain.HeroNews.HeroSeen;
import io.github.aldepe.taverna.heroes.domain.HeroNews.RequestOver;
import io.github.aldepe.taverna.heroes.domain.HeroNews.RequestSeen;
import io.github.aldepe.taverna.heroes.infrastructure.view.BelongingView;
import io.github.aldepe.taverna.heroes.infrastructure.view.BuildView.PurseView;
import io.github.aldepe.taverna.heroes.infrastructure.view.HeroRequestView;
import io.github.aldepe.taverna.heroes.infrastructure.view.HeroView;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema.RequiredMode;
import java.util.List;
import java.util.UUID;

/** What happens to the characters, as the person who receives it can see it. */
@JsonTypeInfo(use = JsonTypeInfo.Id.NAME, property = "type")
@JsonSubTypes({
    @Type(value = HeroMessage.HeroChangedMessage.class, name = "HERO"),
    @Type(value = HeroMessage.HeroGoneMessage.class, name = "HERO_GONE"),
    @Type(value = HeroMessage.CompanionGoneMessage.class, name = "COMPANION_GONE"),
    @Type(value = HeroMessage.PartyLevelMessage.class, name = "PARTY_LEVEL"),
    @Type(value = HeroMessage.GiftMessage.class, name = "GIFT"),
    @Type(value = HeroMessage.RequestMessage.class, name = "REQUEST"),
    @Type(value = HeroMessage.RequestGoneMessage.class, name = "REQUEST_GONE")
})
sealed interface HeroMessage {

    static HeroMessage of(HeroNews news) {
        return switch (news) {
            case HeroSeen(var hero) -> new HeroChangedMessage(HeroView.of(hero));
            case HeroGone(var campaign, var hero) -> new HeroGoneMessage(hero.value());
            case CompanionGone(var campaign, var owner, var companion) ->
                new CompanionGoneMessage(
                        companion.hero().value(), companion.id().value());
            case PartyLevelChanged(var campaign, var level) -> new PartyLevelMessage(level);
            case GiftGiven(var campaign, var hero, var to, var things, var purse) ->
                new GiftMessage(
                        hero.value(), things.stream().map(BelongingView::of).toList(), PurseView.of(purse));
            case RequestSeen(var request) -> new RequestMessage(HeroRequestView.of(request));
            case RequestOver(var request) -> new RequestGoneMessage(request);
        };
    }

    @Schema(description = "Something is different in a sheet. It comes whole, and the last one is always the good one")
    record HeroChangedMessage(
            @Schema(requiredMode = RequiredMode.REQUIRED) HeroView hero) implements HeroMessage {}

    @Schema(description = "It has been deleted, and its character too")
    record HeroGoneMessage(
            @Schema(requiredMode = RequiredMode.REQUIRED) UUID hero) implements HeroMessage {}

    record CompanionGoneMessage(
            @Schema(requiredMode = RequiredMode.REQUIRED) UUID hero,
            @Schema(requiredMode = RequiredMode.REQUIRED) UUID companion)
            implements HeroMessage {}

    @Schema(description = "The DM has said which level the group goes up to")
    record PartyLevelMessage(
            @Schema(requiredMode = RequiredMode.REQUIRED) int level) implements HeroMessage {}

    @Schema(description = "The DM has given them something. It is already in their sheet")
    record GiftMessage(
            @Schema(requiredMode = RequiredMode.REQUIRED) UUID hero,
            @Schema(requiredMode = RequiredMode.REQUIRED) List<BelongingView> things,
            @Schema(requiredMode = RequiredMode.REQUIRED) PurseView purse)
            implements HeroMessage {}

    @Schema(description = "The DM asks for a roll, or somebody has already done it")
    record RequestMessage(
            @Schema(requiredMode = RequiredMode.REQUIRED) HeroRequestView request) implements HeroMessage {}

    record RequestGoneMessage(
            @Schema(requiredMode = RequiredMode.REQUIRED) UUID request) implements HeroMessage {}
}
