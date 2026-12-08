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
        StringBuilder html = new StringBuilder("<h3>Mission history</h3>\n");
        if (history.isEmpty()) {
            return html.append("<p>No missions yet.</p>\n").toString();
        }
        html.append("<ul>\n");
        for (MissionHistoryEntry entry : history) {
            html.append("<li><a href=\"/missions/").append(entry.missionId()).append("\">")
                    .append(HtmlPage.escape(entry.title())).append("</a> (")
                    .append(entry.current() ? "current" : "past").append(")</li>\n");
        }
        return html.append("</ul>\n").toString();
    }
}
