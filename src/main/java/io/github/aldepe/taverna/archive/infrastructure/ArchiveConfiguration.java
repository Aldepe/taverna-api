package io.github.aldepe.taverna.archive.infrastructure;

import io.github.aldepe.taverna.archive.application.BringCampaign;
import io.github.aldepe.taverna.archive.application.MoveCampaigns;
import io.github.aldepe.taverna.archive.application.OtherRowsPort;
import io.github.aldepe.taverna.archive.application.SaveCampaign;
import io.github.aldepe.taverna.archive.application.WaitingRoomPort;
import io.github.aldepe.taverna.identity.AccountDirectory;
import io.github.aldepe.taverna.images.ImageFiles;
import io.github.aldepe.taverna.platform.RunningVersion;
import java.time.Clock;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
class ArchiveConfiguration {

    /** It waits for its turn and for whoever is sending a file, so it has no transaction. What it calls has its own. */
    @Bean
    MoveCampaigns moveCampaigns(
            SaveCampaign saveCampaign,
            BringCampaign bringCampaign,
            WaitingRoomPort room,
            OtherRowsPort others,
            ImageFiles images,
            AccountDirectory accounts,
            RunningVersion version,
            Clock clock) {
        return new MoveCampaigns(saveCampaign, bringCampaign, room, others, images, accounts, version.name(), clock);
    }
}
