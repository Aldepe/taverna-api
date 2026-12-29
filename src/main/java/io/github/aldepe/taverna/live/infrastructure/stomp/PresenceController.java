package io.github.aldepe.taverna.live.infrastructure.stomp;

import io.github.aldepe.taverna.identity.SignedInAccount;
import io.github.aldepe.taverna.live.Arrivals;
import io.github.aldepe.taverna.live.DeviceGone;
import io.github.aldepe.taverna.live.Done;
import io.github.aldepe.taverna.live.application.EnterCampaign;
import io.github.aldepe.taverna.live.application.Presence;
import io.github.aldepe.taverna.live.infrastructure.PresenceNews;
import io.github.aldepe.taverna.shared.CampaignId;
import java.util.List;
import java.util.UUID;
import org.springframework.context.event.EventListener;
import org.springframework.messaging.handler.annotation.DestinationVariable;
import org.springframework.messaging.handler.annotation.Header;
import org.springframework.messaging.handler.annotation.MessageMapping;
import org.springframework.messaging.simp.SimpMessageHeaderAccessor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.web.socket.messaging.SessionDisconnectEvent;

/** Who comes and who goes. */
@Controller
class PresenceController {

    private final EnterCampaign enterCampaign;
    private final Presence presence;
    private final PresenceNews news;
    private final List<DeviceGone> modules;
    private final List<Arrivals> curious;

    PresenceController(
            EnterCampaign enterCampaign,
            Presence presence,
            PresenceNews news,
            List<DeviceGone> modules,
            List<Arrivals> curious) {
        this.enterCampaign = enterCampaign;
        this.presence = presence;
        this.news = news;
        this.modules = List.copyOf(modules);
        this.curious = List.copyOf(curious);
    }

    /** The web asks for the map after the answer, so that nothing can happen in between without hearing about it. */
    @MessageMapping("/campaigns/{campaign}/enter")
    Done enter(
            @AuthenticationPrincipal SignedInAccount me,
            @DestinationVariable UUID campaign,
            @Header(SimpMessageHeaderAccessor.SESSION_ID_HEADER) String device) {
        var here = new CampaignId(campaign);
        enterCampaign.execute(here, me.id(), device).ifPresent(news::changedIn);
        news.changedIn(here);
        curious.forEach(module -> module.arrived(here, me.id()));
        return Done.DONE;
    }

    /** They have closed it, or there has been no sign of them for a while. */
    @EventListener
    void gone(SessionDisconnectEvent event) {
        var device = event.getSessionId();
        modules.forEach(module -> module.gone(device));
        presence.leave(device).ifPresent(news::changedIn);
    }
}
