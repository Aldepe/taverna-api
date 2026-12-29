package io.github.aldepe.taverna.story.infrastructure.persistence;

import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.story.application.NoteRepositoryPort;
import io.github.aldepe.taverna.story.domain.Note;
import io.github.aldepe.taverna.story.domain.NoteId;
import jakarta.persistence.EntityManager;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Repository;

@Repository
class JpaNoteRepository implements NoteRepositoryPort {

    private final NoteJpaRepository notes;
    private final EntityManager entities;

    JpaNoteRepository(NoteJpaRepository notes, EntityManager entities) {
        this.notes = notes;
        this.entities = entities;
    }

    @Override
    public Optional<Note> find(CampaignId campaign, NoteId id) {
        return notes.findByCampaignIdAndId(campaign.value(), id.value()).map(NoteEntity::toNote);
    }

    @Override
    public List<Note> in(CampaignId campaign) {
        return notes.findByCampaignIdOrderByChangedAtDesc(campaign.value()).stream()
                .map(NoteEntity::toNote)
                .toList();
    }

    @Override
    public int count(CampaignId campaign, AccountId author) {
        return notes.countByCampaignIdAndAuthorId(campaign.value(), author.value());
    }

    @Override
    public void add(Note note) {
        entities.persist(new NoteEntity(note));
    }

    @Override
    public void save(Note note) {
        notes.findById(note.id().value()).orElseThrow().edit(note);
    }

    @Override
    public void delete(NoteId id) {
        notes.deleteDirectly(id.value());
    }
}
