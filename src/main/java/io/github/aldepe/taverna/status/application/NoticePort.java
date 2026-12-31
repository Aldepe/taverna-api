package io.github.aldepe.taverna.status.application;

import io.github.aldepe.taverna.status.Trouble;

/** Tells whoever has the PC in front, even when they do not have Taverna open. */
public interface NoticePort {

    void show(Trouble trouble);
}
