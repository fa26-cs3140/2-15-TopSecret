package org.model;

import org.junit.jupiter.api.Test;
import org.model.Mission.MissionRuleId;

import static org.junit.jupiter.api.Assertions.*;

public class MissionTest {
    @Test
    void testConstructorAndGetters() {
        Mission mission = new Mission(1, "Test Name", new int[] {1, 2, 3}, new int[] {3, 5, 6}, 2, 1, true);

        assertEquals(1, mission.getId());
        assertEquals("Test Name", mission.getTitle());
        for (int i = 0; i < 3; i++)
        {
            assertEquals(new int[] {1, 2, 3}[i], mission.getBriefIds()[i]);
            assertEquals(new int[] {3, 5, 6}[i], mission.getAgentIds()[i]);

        }
        assertEquals("[ 1, 2, 3 ]", mission.getBriefIdsAsString());
        assertEquals("[ 3, 5, 6 ]", mission.getAgentIdsAsString());
        assertEquals(MissionRuleId.MOSCOW, mission.getMissionRule());
        assertEquals(true, mission.isActive());
        assertEquals(2, mission.getFacilityId());
    }

    @Test
    void testSetFacilityId() {
        Mission mission = new Mission(1, "Test Name", new int[] {1, 2, 3}, new int[] {3, 5, 6}, 2, 1, true);
        mission.setFacilityId(3);

        assertEquals(3, mission.getFacilityId());
        // Mission ID should remain unchanged
        assertEquals(1, mission.getId());
    }

    @Test
    void testInvalidId() {
        assertThrows(IllegalArgumentException.class, () -> new Mission(0, "Test Name", new int[] {1, 2, 3}, new int[] {3, 5, 6}, 2, 1, true));
        assertThrows(IllegalArgumentException.class, () -> new Mission(-2, "Test Name", new int[] {1, 2, 3}, new int[] {3, 5, 6}, 2, 1, true));
    }

    @Test
    void testInvalidFacilityId() {
        assertThrows(IllegalArgumentException.class, () -> new Mission(1, "Test Name", new int[] {1, 2, 3}, new int[] {3, 5, 6}, 0, 1, true));
        assertThrows(IllegalArgumentException.class, () -> new Mission(1, "Test Name", new int[] {1, 2, 3}, new int[] {3, 5, 6}, -1, 1, true));
    }

    @Test
    void testInvalidFacilityIdSetter() {
        Mission mission = new Mission(1, "Test Name", new int[] {1, 2, 3}, new int[] {3, 5, 6}, 2, 1, true);

        assertThrows(IllegalArgumentException.class, () -> mission.setFacilityId(0));
        assertThrows(IllegalArgumentException.class, () -> mission.setFacilityId(-1));

        // Invalid updates shouold leave the object unchanged
        assertEquals(2, mission.getFacilityId());
    }

    @Test
    void testInvalidMissionRule() {
        assertThrows(IllegalArgumentException.class, 
                () -> new Mission(1, "Test", new int[] {1, 2, 3}, new int[] {3, 5, 6}, 2, 100, true));
    }

    @Test
    void activityCanBeChangedAndRuleIdentifiersRemainValid() {
        assertNotNull(new MissionRuleId());
        assertTrue(MissionRuleId.validateID(MissionRuleId.MOSCOW));
        assertFalse(MissionRuleId.validateID(0));
        Mission mission = new Mission(1, "Recon", new int[0], new int[0], 1, MissionRuleId.MOSCOW, true);
        mission.setActive(false);
        assertFalse(mission.isActive());
        mission.setActive(true);
        assertTrue(mission.isActive());
    }
}
