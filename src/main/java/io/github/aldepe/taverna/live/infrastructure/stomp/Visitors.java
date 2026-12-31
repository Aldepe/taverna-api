package io.github.aldepe.taverna.live.infrastructure.stomp;

import io.github.aldepe.taverna.live.WhoIsHere;
import io.github.aldepe.taverna.live.application.Presence;
import java.util.List;
import org.springframework.stereotype.Component;

/** Who is here, with what is known of their devices. */
@Component
class Visitors implements WhoIsHere {

    private final Presence presence;
    private final Devices devices;

    Visitors(Presence presence, Devices devices) {
        this.presence = presence;
        this.devices = devices;
    }

    @Override
    public List<Visitor> everywhere() {
        return presence.everywhere().stream()
                .map(guest -> new Visitor(
                        guest.listener().account(),
                        devices.browserOf(guest.listener().device()),
                        guest.comfort()))
                .toList();
    }
}
