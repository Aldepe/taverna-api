package io.github.aldepe.taverna;

import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import io.github.aldepe.taverna.People.Person;
import io.github.aldepe.taverna.campaigns.application.MembershipRepositoryPort;
import io.github.aldepe.taverna.campaigns.domain.Membership;
import io.github.aldepe.taverna.campaigns.domain.Role;
import io.github.aldepe.taverna.shared.CampaignId;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import org.springframework.boot.test.context.TestComponent;
import org.springframework.transaction.support.TransactionTemplate;

/** Campaigns that already have people in them, for the tests that begin after that. */
@TestComponent
public class Campaigns {

    private final People people;
    private final MembershipRepositoryPort members;
    private final TransactionTemplate transaction;

    Campaigns(People people, MembershipRepositoryPort members, TransactionTemplate transaction) {
        this.people = people;
        this.members = members;
        this.transaction = transaction;
    }

    public record Table(String id, Person dm, Person player) {}

    public Table withAPlayer() throws Exception {
        var dm = people.signedIn("Nerea");
        var id = create(dm, "La sombra del faro");
        return new Table(id, dm, join(id, "Jon"));
    }

    public String create(Person dm, String name) throws Exception {
        return JsonPath.read(
                dm.post("/api/v1/campaigns", Map.of("name", name, "description", ""))
                        .andExpect(status().isCreated())
                        .andReturn()
                        .getResponse()
                        .getContentAsString(),
                "$.id");
    }

    /** Somebody else who plays in it. */
    public Person join(String campaign, String name) throws Exception {
        var player = people.signedIn(name);
        var membership =
                new Membership(new CampaignId(UUID.fromString(campaign)), player.id, Role.PLAYER, Instant.now());
        transaction.executeWithoutResult(status -> members.add(membership));
        return player;
    }
}
