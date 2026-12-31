package io.github.aldepe.taverna.archive.infrastructure.rows;

import io.github.aldepe.taverna.archive.application.CampaignRowsPort;
import io.github.aldepe.taverna.archive.application.RowSource;
import io.github.aldepe.taverna.archive.domain.Parcel;
import io.github.aldepe.taverna.archive.domain.SavedCampaign.Contents;
import io.github.aldepe.taverna.archive.domain.SavedCampaign.Person;
import io.github.aldepe.taverna.images.ImageFiles.Stored;
import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.CampaignId;
import jakarta.persistence.EntityManager;
import java.util.List;
import java.util.Set;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.json.JsonMapper;

/** The campaigns of the database of this Taverna. What its tables are like is asked each time, because it is quick. */
@Component
class OurCampaignRows implements CampaignRowsPort {

    private final JdbcClient database;
    private final EntityManager entities;
    private final JsonMapper mapper;
    private final Modernizer modernizer;
    private final TransactionTemplate asOneMoment;

    OurCampaignRows(
            JdbcClient database,
            EntityManager entities,
            JsonMapper mapper,
            Modernizer modernizer,
            PlatformTransactionManager transactions) {
        this.database = database;
        this.entities = entities;
        this.mapper = mapper;
        this.modernizer = modernizer;
        this.asOneMoment = new TransactionTemplate(transactions);
        this.asOneMoment.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
        this.asOneMoment.setIsolationLevel(TransactionDefinition.ISOLATION_REPEATABLE_READ);
        this.asOneMoment.setReadOnly(true);
    }

    private CampaignRows rows() {
        return new CampaignRows(database, mapper, modernizer);
    }

    /** People may be playing. All the rows are from the same moment, even if somebody changes something in the middle. */
    @Override
    public Parcel read(CampaignId campaign) {
        return asOneMoment.execute(status -> rows().read(campaign));
    }

    @Override
    public Planted plant(RowSource rows, AccountId dm, Set<AccountId> players) {
        entities.flush();
        return rows().plant(rows, dm, players);
    }

    @Override
    public String nameOf(Parcel parcel) {
        return rows().nameOf(parcel);
    }

    @Override
    public List<Person> peopleIn(Parcel parcel) {
        return rows().peopleIn(parcel);
    }

    @Override
    public Contents contentsOf(Parcel parcel) {
        return rows().contentsOf(parcel);
    }

    @Override
    public List<Stored> imagesIn(Parcel parcel) {
        return StoredImages.in(parcel, mapper);
    }

    @Override
    public int schema() {
        return rows().schema();
    }

    @Override
    public RowSource modernised(RowSource rows, int schema) {
        return rows().modernised(rows, schema);
    }
}
