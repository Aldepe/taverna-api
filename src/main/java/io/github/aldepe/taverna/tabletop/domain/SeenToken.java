package io.github.aldepe.taverna.tabletop.domain;

/** A token, as somebody gets to know it. This is what travels, and never the token itself. */
public record SeenToken(TokenId id, SeenCreature creature, Point at, int rotation, boolean hidden, int version) {}
