package io.github.aldepe.taverna.story.application;

import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.story.domain.Note;
import io.github.aldepe.taverna.story.domain.NoteId;
import java.util.List;
import java.util.Optional;

public interface NoteRepositoryPort {

    Optional<Note> find(CampaignId campaign, NoteId id);

    /** The last one that was changed goes first. */
    List<Note> in(CampaignId campaign);

    int count(CampaignId campaign, AccountId author);

    void add(Note note);

    void save(Note note);

    void delete(NoteId id);
}
