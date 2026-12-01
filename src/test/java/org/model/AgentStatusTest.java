package org.model;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class AgentStatusTest {

    @Test
    void labelsAreInDisplayOrder() {
        assertEquals(List.of("Active", "Inactive", "Dead"), AgentStatus.labels());
        assertEquals("Dead", AgentStatus.DEAD.getLabel());
    }

    @Test
    void onlyActiveAgentsCanBeAssigned() {
        assertTrue(AgentStatus.ACTIVE.canBeAssigned());
        assertFalse(AgentStatus.INACTIVE.canBeAssigned());
        assertFalse(AgentStatus.DEAD.canBeAssigned());
    }

    @Test
    void fromLabelIgnoresCaseAndRejectsAnythingElse() {
        assertEquals(AgentStatus.INACTIVE, AgentStatus.fromLabel("inactive"));
        assertThrows(IllegalArgumentException.class, () -> AgentStatus.fromLabel("Retired"));
        assertThrows(IllegalArgumentException.class, () -> AgentStatus.fromLabel(null));
    }

    @Test
    void defaultDependsOnTheDateOfDeath() {
        assertEquals(AgentStatus.ACTIVE, AgentStatus.defaultFor(null));
        assertEquals(AgentStatus.DEAD, AgentStatus.defaultFor("2020-01-01"));
    }
}
