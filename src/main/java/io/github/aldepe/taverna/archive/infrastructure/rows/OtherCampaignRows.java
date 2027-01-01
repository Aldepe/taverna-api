package io.github.aldepe.taverna.archive.infrastructure.rows;

import io.github.aldepe.taverna.archive.application.CampaignRowsPort;
import io.github.aldepe.taverna.archive.application.OtherRowsPort;
import java.sql.Connection;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.datasource.SingleConnectionDataSource;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

@Component
class OtherCampaignRows implements OtherRowsPort {

    private final JsonMapper mapper;
    private final Modernizer modernizer;

    OtherCampaignRows(JsonMapper mapper, Modernizer modernizer) {
        this.mapper = mapper;
        this.modernizer = modernizer;
    }

    @Override
    public CampaignRowsPort in(Connection database) {
        return new CampaignRows(JdbcClient.create(new SingleConnectionDataSource(database, true)), mapper, modernizer);
    }
}
