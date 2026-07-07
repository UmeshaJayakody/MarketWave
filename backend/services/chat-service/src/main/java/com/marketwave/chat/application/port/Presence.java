package com.marketwave.chat.application.port;

import java.util.UUID;

/** Whether a user has a live connection to any hub instance right now. */
public interface Presence {

    /** Best effort: false when unknown (so a notification is sent rather than missed). */
    boolean isConnected(UUID userId);
}
