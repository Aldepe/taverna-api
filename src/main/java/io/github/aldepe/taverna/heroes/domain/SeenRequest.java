package io.github.aldepe.taverna.heroes.domain;

import io.github.aldepe.taverna.heroes.domain.Request.Asked;
import io.github.aldepe.taverna.heroes.domain.Request.Damage;
import io.github.aldepe.taverna.rulebook.RollKind;
import io.github.aldepe.taverna.shared.CreatureId;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Something that the DM has asked for, as somebody gets to know it. Only the DM knows how hard it is and who passes. */
public record SeenRequest(
        UUID id,
        RollKind kind,
        String key,
        String label,
        boolean blind,
        Instant at,
        List<CreatureId> waiting,
        Optional<Whole> whole) {

    /** The part of the DM. */
    public record Whole(Optional<Integer> difficulty, Optional<Damage> damage, List<Asked> asked) {}

    public SeenRequest {
        waiting = List.copyOf(waiting);
    }

    static SeenRequest of(Request request, List<Asked> theirs, boolean isTheDm) {
        return new SeenRequest(
                request.id(),
                request.kind(),
                request.key(),
                request.label(),
                request.blind(),
                request.at(),
                theirs.stream()
                        .filter(each -> each.result().isEmpty())
                        .map(Asked::creature)
                        .toList(),
                Optional.of(new Whole(request.difficulty(), request.damage(), request.asked()))
                        .filter(it -> isTheDm));
    }
}
