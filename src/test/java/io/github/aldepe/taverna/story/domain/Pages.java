package io.github.aldepe.taverna.story.domain;

import io.github.aldepe.taverna.shared.AccountId;
import io.github.aldepe.taverna.shared.CampaignId;
import io.github.aldepe.taverna.shared.ImageId;
import io.github.aldepe.taverna.shared.MapId;
import io.github.aldepe.taverna.shared.PageId;
import java.time.Instant;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/** Pages and pieces for the tests, with only what each test is about. */
public final class Pages {

    public static final CampaignId CAMPAIGN = CampaignId.random();
    public static final Instant NOW = Instant.parse("2026-12-29T18:00:00Z");
    public static final Readers EVERYBODY = Readers.everybody(NOW);

    private Pages() {}

    public static Page page(PageKind kind, String title) {
        return Page.begun(new PageId(UUID.randomUUID()), CAMPAIGN, kind, title, Optional.empty(), 0);
    }

    public static Page scene(String title) {
        return page(PageKind.SCENE, title);
    }

    /** How the players know it. */
    static Page alias(Page page, String title) {
        var cover = page.cover();
        return page.covered(new Cover(
                cover.title(),
                title,
                cover.tags(),
                cover.status(),
                cover.map(),
                cover.weather(),
                cover.heldOn(),
                cover.focus()));
    }

    public static Page withMap(Page page, MapId map) {
        var cover = page.cover();
        return page.covered(new Cover(
                cover.title(),
                cover.playersTitle(),
                cover.tags(),
                cover.status(),
                Optional.of(map),
                cover.weather(),
                cover.heldOn(),
                cover.focus()));
    }

    public static Readers only(AccountId... players) {
        return Readers.only(Set.of(players), NOW);
    }

    static Piece piece(Page page, PieceKind kind, String text, Readers readers) {
        return new Piece(
                new PieceId(UUID.randomUUID()),
                page.id(),
                kind,
                new Content("", "", new MarkedText(text)),
                Optional.empty(),
                kind == PieceKind.PICTURE ? Optional.of(ImageId.random()) : Optional.empty(),
                false,
                readers,
                0,
                0);
    }

    static Piece link(Page page, Page to, Readers readers) {
        return new Piece(
                new PieceId(UUID.randomUUID()),
                page.id(),
                PieceKind.LINK,
                Content.EMPTY,
                Optional.of(to.id()),
                Optional.empty(),
                false,
                readers,
                0,
                0);
    }
}
