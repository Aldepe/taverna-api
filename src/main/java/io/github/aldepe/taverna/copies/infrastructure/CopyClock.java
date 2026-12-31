package io.github.aldepe.taverna.copies.infrastructure;

import io.github.aldepe.taverna.archive.OldCampaigns;
import io.github.aldepe.taverna.copies.application.ContentMarkPort;
import io.github.aldepe.taverna.copies.application.CopyMakerPort;
import io.github.aldepe.taverna.copies.application.CopyRounds;
import io.github.aldepe.taverna.copies.application.CopyShelfPort;
import io.github.aldepe.taverna.copies.domain.CopyReason;
import io.github.aldepe.taverna.live.WhoIsHere;
import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.shared.RefusedException;
import java.time.Clock;
import java.util.Optional;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.DisposableBean;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.stereotype.Component;

/** Makes the copies aside, one after the other. */
@Component
public class CopyClock implements ApplicationRunner, DisposableBean {

    private static final Logger LOG = LoggerFactory.getLogger(CopyClock.class);
    private static final int MINUTES_BETWEEN_LOOKS = 2;

    private final CopyRounds rounds;
    private final ScheduledExecutorService aside = new ScheduledThreadPoolExecutor(
            1, Thread.ofPlatform().name("copies").daemon().factory());

    CopyClock(CopyRounds rounds) {
        this.rounds = rounds;
    }

    @Override
    public void run(ApplicationArguments arguments) {
        if (rounds.arePossible()) {
            aside.scheduleWithFixedDelay(
                    () -> tryTo(rounds::look), MINUTES_BETWEEN_LOOKS, MINUTES_BETWEEN_LOOKS, TimeUnit.MINUTES);
        }
    }

    public void makeOneNow() {
        aside.execute(() -> tryTo(() -> rounds.make(CopyReason.HAND, false)));
    }

    public void recover(String copy, CampaignId campaign, AccountId keeper) {
        aside.execute(() -> tryTo(() -> rounds.recover(copy, campaign, keeper)));
    }

    /** If an error got out of here, there would never be another copy. */
    private static void tryTo(Runnable work) {
        try {
            work.run();
        } catch (RefusedException already) {
            LOG.debug("There was already one being made", already);
        } catch (RuntimeException error) {
            LOG.error("The copies could not be looked after", error);
        }
    }

    @Override
    public void destroy() {
        aside.shutdownNow();
    }

    @Configuration(proxyBeanMethods = false)
    static class Rounds {

        @Bean
        CopyRounds copyRounds(
                Optional<CopyMakerPort> maker,
                CopyShelfPort shelf,
                ContentMarkPort mark,
                WhoIsHere people,
                OldCampaigns campaigns,
                Clock clock) {
            return new CopyRounds(maker, shelf, mark, people, campaigns, clock);
        }
    }
}
