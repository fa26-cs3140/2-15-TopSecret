package org.view;

import org.model.Brief;

import java.util.List;
import java.util.stream.Collectors;

// For JSON serialization (converting brief to JSON)
public final class MissionBriefJsonView {

    private MissionBriefJsonView() { }

    public static String render(int missionId, List<Brief> briefs) {
        return briefs
                .stream()
                .map(brief -> "{\"id\":" + brief.getId()
                        + ",\"title\":" + quote(brief.getTitle())
                        + ",\"date\":" + quote(brief.getDate())
                        + ",\"text\":" + quote(brief.getText())
                        + ",\"missionId\":" + missionId + "}")
                .collect(Collectors.joining(",", "[", "]"));
    }

    // Handles quotation marks, backslashes, newlines, tabs, and other control characters
    private static String quote(String value) {
        StringBuilder json = new StringBuilder("\"");

        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);

            switch (c) {
                case '"' -> json.append("\\\"");
                case '\\' -> json.append("\\\\");
                case '\b' -> json.append("\\b");
                case '\f' -> json.append("\\f");
                case '\n' -> json.append("\\n");
                case '\r' -> json.append("\\r");
                case '\t' -> json.append("\\t");

                default -> {
                    if (c < 0x20 || Character.isSurrogate(c)) {
                        json.append(String.format("\\u%04x", (int) c));
                    } else {
                        json.append(c);
                    }
                }
            }
        }

        return json.append('"').toString();
    }
}