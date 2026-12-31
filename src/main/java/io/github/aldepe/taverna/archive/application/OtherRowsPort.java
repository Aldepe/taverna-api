package io.github.aldepe.taverna.archive.application;

import java.sql.Connection;

/** The campaigns of another database. */
@FunctionalInterface
public interface OtherRowsPort {
    CampaignRowsPort in(Connection database);
}
