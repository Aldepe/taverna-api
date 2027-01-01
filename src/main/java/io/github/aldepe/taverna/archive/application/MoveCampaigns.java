package io.github.aldepe.taverna.archive.application;

import io.github.aldepe.taverna.archive.OldCampaigns;
import io.github.aldepe.taverna.archive.application.BringCampaign.Preview;
import io.github.aldepe.taverna.archive.application.WaitingRoomPort.Waiting;
import io.github.aldepe.taverna.archive.domain.ArchiveProblem;
import io.github.aldepe.taverna.archive.domain.SavedCampaign;
import io.github.aldepe.taverna.identity.AccountDirectory;
import io.github.aldepe.taverna.images.ImageFiles;
import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.shared.RefusedException;
import java.io.InputStream;
import java.nio.file.Path;
import java.sql.Connection;
import java.time.Clock;
import java.time.Duration;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;

/**
 * Takes campaigns out in a file and brings them in from one. A whole campaign needs a lot of memory, so there is only one
 * at a time and the others wait for their turn.
 */
public class MoveCampaigns implements OldCampaigns {

    /** How long a file waits for somebody to say what they want to do with it. */
    private static final Duration KEPT = Duration.ofHours(1);

    private static final Duration PATIENCE = Duration.ofSeconds(40);

    private final SaveCampaign saveCampaign;
    private final BringCampaign bringCampaign;
    private final WaitingRoomPort room;
    private final OtherRowsPort others;
    private final ImageFiles images;
    private final AccountDirectory accounts;
    private final String taverna;
    private final Clock clock;
    private final Semaphore turn = new Semaphore(1, true);

    /** @param taverna the version that is running, for whoever looks into a file */
    public MoveCampaigns(
            SaveCampaign saveCampaign,
            BringCampaign bringCampaign,
            WaitingRoomPort room,
            OtherRowsPort others,
            ImageFiles images,
            AccountDirectory accounts,
            String taverna,
            Clock clock) {
        this.saveCampaign = saveCampaign;
        this.bringCampaign = bringCampaign;
        this.room = room;
        this.others = others;
        this.images = images;
        this.accounts = accounts;
        this.taverna = taverna;
        this.clock = clock;
    }

    /** A file that is ready to be taken away. */
    public record Ready(UUID id, SavedCampaign campaign, Path path, long bytes) {}

    /** A file that somebody has sent, and what is in it. */
    public record Arrived(UUID id, Preview preview) {}

    public Ready save(CampaignId campaign, AccountId who) {
        var id = UUID.randomUUID();
        var saved = alone(() -> room.make(who, id, path -> saveCampaign.execute(campaign, who, taverna, path)));
        var file = find(who, id);
        return new Ready(id, saved, file.path(), file.bytes());
    }

    public Ready take(AccountId who, UUID id) {
        var file = find(who, id);
        var saved = alone(() -> bringCampaign.look(file.path(), who)).campaign();
        return new Ready(id, saved, file.path(), file.bytes());
    }

    public Arrived receive(AccountId who, InputStream content) {
        var id = UUID.randomUUID();
        room.receive(who, id, content);
        try {
            return new Arrived(id, alone(() -> bringCampaign.look(find(who, id).path(), who)));
        } catch (RefusedException notGood) {
            room.forget(who, id);
            throw notGood;
        }
    }

    public CampaignId bring(AccountId who, UUID id) {
        var file = find(who, id);
        room.mustHaveRoomFor(file.bytes());
        var campaign = alone(() -> bringCampaign.execute(file.path(), who));
        room.forget(who, id);
        return campaign;
    }

    /** Through a file like the others, so that it is looked at in the same way. */
    @Override
    public Brought bring(Connection database, Path pictures, CampaignId campaign, AccountId keeper) {
        var id = UUID.randomUUID();
        return alone(() -> {
            try {
                var saved = room.make(
                        keeper,
                        id,
                        path -> saveCampaign.from(others.in(database), images.in(pictures), campaign, taverna, path));
                var before = saved.dm().account();
                var dm = accounts.namesOf(Set.of(before)).isEmpty() ? keeper : before;
                return new Brought(bringCampaign.recover(find(keeper, id).path(), dm, keeper), saved.name(), dm);
            } finally {
                room.forget(keeper, id);
            }
        });
    }

    public void forgetTheOldOnes() {
        room.forgetTheOnesBefore(clock.instant().minus(KEPT));
    }

    private Waiting find(AccountId who, UUID id) {
        return room.find(who, id).orElseThrow(() -> new RefusedException(ArchiveProblem.FILE_NOT_FOUND));
    }

    private <T> T alone(Supplier<T> work) {
        try {
            if (!turn.tryAcquire(PATIENCE.toSeconds(), TimeUnit.SECONDS)) {
                throw new RefusedException(ArchiveProblem.ANOTHER_ONE_IS_MOVING);
            }
        } catch (InterruptedException closing) {
            Thread.currentThread().interrupt();
            throw new RefusedException(ArchiveProblem.ANOTHER_ONE_IS_MOVING, closing);
        }
        try {
            return work.get();
        } finally {
            turn.release();
        }
    }
}
