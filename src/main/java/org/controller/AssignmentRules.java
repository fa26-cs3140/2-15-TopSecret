package org.controller;

import org.model.Agent;

import java.util.List;

// Rules for assigning agents to missions, shared by the web and the terminal.
// The mission status rule (feature b) belongs here too.
final class AssignmentRules {

    private AssignmentRules() {
        // Utility class -> not instantiated
    }

    // Throws IllegalArgumentException naming the first agent whose status does not allow an assignment.
    static void requireAssignable(List<Agent> agents) {
        // TODO (HW8 week 2, feature g)
        throw new UnsupportedOperationException("Not implemented yet.");
    }
}
