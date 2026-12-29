package io.github.aldepe.taverna.live;

/** For the modules that remember something of a device while it is connected. */
public interface DeviceGone {
    void gone(String device);
}
