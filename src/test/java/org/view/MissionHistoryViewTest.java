package org.view;

import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;
import org.model.MissionHistoryEntry;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@Disabled("HW8 week 2: mission history (feature h)")
class MissionHistoryViewTest {

    @Test
    void linksEachMissionAndMarksItCurrentOrPast() {
        String html = MissionHistoryView.section(List.of(
                new MissionHistoryEntry(1, "Recon <East>", false), new MissionHistoryEntry(2, "Sandtrap", true)));

        assertTrue(html.contains("<h3>Mission history</h3>"));
        assertTrue(html.contains("<a href=\"/missions/1\">Recon &lt;East&gt;</a> (past)"));
        assertTrue(html.contains("<a href=\"/missions/2\">Sandtrap</a> (current)"));
    }

    @Test
    void saysWhenThereIsNoHistory() {
        assertTrue(MissionHistoryView.section(List.of()).contains("No missions yet."));
    }
}
