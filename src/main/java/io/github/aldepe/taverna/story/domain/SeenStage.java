package io.github.aldepe.taverna.story.domain;

import java.util.Optional;

/** What is going on now, as somebody can know it. */
public record SeenStage(Optional<PageId> scene, Optional<PageId> session) {}
