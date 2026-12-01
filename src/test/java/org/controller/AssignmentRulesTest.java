package org.controller;

import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;
import org.model.Agent;
import org.model.AgentStatus;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@Disabled("HW8 week 2: agent status rules (feature g)")
class AssignmentRulesTest {

    private static Agent agent(String name, AgentStatus status) {
        return new Agent(1, name, "1990-01-01", null, null, 1, status);
    }

    @Test
    void activeAgentsOrNoAgentsAreAllowed() {
        assertDoesNotThrow(() -> AssignmentRules.requireAssignable(List.of()));
        assertDoesNotThrow(() -> AssignmentRules.requireAssignable(List.of(agent("Ghost", AgentStatus.ACTIVE))));
    }

    @Test
    void inactiveAndDeadAgentsAreRejectedByName() {
        for (AgentStatus status : List.of(AgentStatus.INACTIVE, AgentStatus.DEAD)) {
            List<Agent> agents = List.of(agent("Ghost", AgentStatus.ACTIVE), agent("Mirage", status));

            String error = assertThrows(IllegalArgumentException.class,
                    () -> AssignmentRules.requireAssignable(agents)).getMessage();
            assertTrue(error.contains("Mirage"));
            assertTrue(error.contains(status.getLabel()));
        }
    }
}
