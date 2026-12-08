package org.view;

import org.junit.jupiter.api.Test;
import org.model.Brief;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.*;

class MissionBriefJsonViewTest {

    @Test
    void serializesEmptyAndMultipleBriefs() {
        assertEquals("[]", MissionBriefJsonView.render(7, List.of()));

        Brief a = new Brief(1, "A", "2026-12-05", "First", null);
        Brief b = new Brief(2, "B", "2026-12-06", "Second", null);

        String expected =
                "[{\"id\":1,\"title\":\"A\",\"date\":\"2026-12-05\","
                        + "\"text\":\"First\",\"missionId\":7},"
                        + "{\"id\":2,\"title\":\"B\",\"date\":\"2026-12-06\","
                        + "\"text\":\"Second\",\"missionId\":7}]";

        assertEquals(expected, MissionBriefJsonView.render(7, List.of(a, b)));
    }

    @Test
    void escapesJsonControlCharactersAndPreservesUnicode() {
        Brief brief = new Brief(
                1,
                "A\"\\",
                "2026-12-05",
                "\b\f\n\r\t" + (char) 0 + "é😀",
                null
        );

        String expected =
                "[{\"id\":1,\"title\":\"A\\\"\\\\\","
                    + "\"date\":\"2026-12-05\","
                    + "\"text\":\"\\b\\f\\n\\r\\t\\u0000é\\ud83d\\ude00\","
                    + "\"missionId\":7}]";

        assertEquals(expected, MissionBriefJsonView.render(7, List.of(brief)));
    }

    @Test
    void coversPrivateConstructor() throws Exception {
        var constructor = MissionBriefJsonView.class.getDeclaredConstructor();

        constructor.setAccessible(true);

        assertNotNull(constructor.newInstance());
    }

    @Test
    void serializesSingleBrief() {
        Brief brief = new Brief(
                1,
                "Recon",
                "2026-12-05",
                "Mission details",
                null
        );

        String expected =
                "[{\"id\":1,\"title\":\"Recon\","
                        + "\"date\":\"2026-12-05\","
                        + "\"text\":\"Mission details\","
                        + "\"missionId\":7}]";

        assertEquals(expected, MissionBriefJsonView.render(7, List.of(brief)));
    }

    @Test
    void usesRequestedMissionIdInsteadOfBriefMissionId() {
        Brief brief = new Brief(
                1,
                "Recon",
                "2026-12-05",
                "Mission details",
                99
        );

        String json = MissionBriefJsonView.render(7, List.of(brief));

        assertTrue(json.contains("\"missionId\":7"));
        assertFalse(json.contains("\"missionId\":99"));
    }
}