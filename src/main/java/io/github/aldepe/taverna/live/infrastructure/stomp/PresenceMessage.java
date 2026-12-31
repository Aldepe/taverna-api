package io.github.aldepe.taverna.live.infrastructure.stomp;

import com.fasterxml.jackson.annotation.JsonSubTypes;
import com.fasterxml.jackson.annotation.JsonSubTypes.Type;
import com.fasterxml.jackson.annotation.JsonTypeInfo;
import io.github.aldepe.taverna.live.application.MessengerPort.Person;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema.RequiredMode;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** What the server says about the people, and not about the table. */
@JsonTypeInfo(use = JsonTypeInfo.Id.NAME, property = "type")
@JsonSubTypes({
    @Type(value = PresenceMessage.PeopleMessage.class, name = "PEOPLE"),
    @Type(value = PresenceMessage.OutMessage.class, name = "OUT"),
    @Type(value = PresenceMessage.ClosingMessage.class, name = "CLOSING"),
    @Type(value = PresenceMessage.AgainMessage.class, name = "AGAIN")
})
sealed interface PresenceMessage {

    @Schema(
            description =
                    "Everybody in the campaign, the DM first. It comes whole each time that somebody comes or goes")
    record PeopleMessage(
            @Schema(requiredMode = RequiredMode.REQUIRED) List<PersonView> people) implements PresenceMessage {

        static PeopleMessage of(List<Person> people) {
            return new PeopleMessage(people.stream().map(PersonView::of).toList());
        }
    }

    @Schema(
            description =
                    "There is nothing else to hear: they are not in the campaign any more, or it has been deleted")
    record OutMessage() implements PresenceMessage {}

    @Schema(description = "What is on the screen may be old. It has to be asked for again, as after a cut")
    record AgainMessage() implements PresenceMessage {}

    @Schema(description = "Whoever has Taverna in their PC is going to close it")
    record ClosingMessage(
            @Schema(requiredMode = RequiredMode.REQUIRED) Instant at,

            @Schema(requiredMode = RequiredMode.REQUIRED, description = "Whether it is only for a moment")
            boolean comesBack)
            implements PresenceMessage {}

    record PersonView(
            @Schema(requiredMode = RequiredMode.REQUIRED) UUID account,
            @Schema(requiredMode = RequiredMode.REQUIRED) String name,
            @Schema(requiredMode = RequiredMode.REQUIRED) boolean dm,

            @Schema(requiredMode = RequiredMode.REQUIRED, description = "Whether they have the campaign open now")
            boolean here) {

        static PersonView of(Person person) {
            return new PersonView(person.account().value(), person.name(), person.dm(), person.here());
        }
    }
}
