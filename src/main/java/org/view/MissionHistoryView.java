package org.view;

import org.model.MissionHistoryEntry;

import java.util.List;

// The mission history section of an agent's page in the web view.
public final class MissionHistoryView {

    private MissionHistoryView() {
        // Utility class -> not instantiated
    }

    // A heading and one linked mission per line, marked current or past.
    public static String section(List<MissionHistoryEntry> history) {
        // TODO (HW8 week 2, feature h)
        throw new UnsupportedOperationException("Not implemented yet.");
    }
}
