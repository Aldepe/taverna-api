package io.github.aldepe.taverna.status.application;

import io.github.aldepe.taverna.status.domain.Gauges;

public interface GaugesPort {

    Gauges read();
}
