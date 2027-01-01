package io.github.aldepe.taverna.tabletop.application;

import io.github.aldepe.taverna.archive.Trash;
import io.github.aldepe.taverna.archive.Trash.Discard;
import io.github.aldepe.taverna.images.ImageLibrary;
import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.shared.Deletable;
import io.github.aldepe.taverna.shared.MapId;
import io.github.aldepe.taverna.shared.UseCase;
import io.github.aldepe.taverna.tabletop.domain.TableEvent.TableChanged;
import java.util.Optional;

/** With its image, its drawings and its tokens, although the characters stay in the campaign. If it was on the table, the table stays empty. */
@UseCase
public class DeleteMap {

    private final Desk desk;
    private final BattleMapRepositoryPort maps;
    private final CreatureRepositoryPort creatures;
    private final HandsPort hands;
    private final ImageLibrary images;
    private final TableEventsPort events;
    private final Trash trash;

    DeleteMap(
            Desk desk,
            BattleMapRepositoryPort maps,
            CreatureRepositoryPort creatures,
            HandsPort hands,
            ImageLibrary images,
            TableEventsPort events,
            Trash trash) {
        this.desk = desk;
        this.maps = maps;
        this.creatures = creatures;
        this.hands = hands;
        this.images = images;
        this.events = events;
        this.trash = trash;
    }

    public void execute(CampaignId campaign, MapId id, AccountId who) {
        var turn = desk.turnOfDm(campaign, who);
        var open = turn.open(id);
        if (open.onTable()) {
            events.publish(new TableChanged(turn.change(table -> table.showing(Optional.empty()))));
        }
        hands.in(campaign).stream()
                .filter(held -> held.map().id().equals(id))
                .forEach(held -> hands.letGo(held.token().id()));
        trash.keeping(
                Discard.of(campaign, who, Deletable.MAP, id.value(), open.map().name()), () -> {
                    maps.delete(id);
                    creatures.deleteAbandoned(campaign);
                    images.delete(open.map().image());
                });
    }
}
