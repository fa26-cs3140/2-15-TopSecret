package org.managers;

import org.model.MissionHistoryEntry;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.List;

// Remembers every mission an agent has been assigned to, even after the agent leaves it.
// Table: agent_mission_history (agentId, missionId), with both columns as the primary key.
public final class MissionHistoryStore {

    private final String url;

    public MissionHistoryStore(String url) {
        if (url == null || url.isBlank()) {
            throw new IllegalArgumentException("Database URL cannot be null or blank.");
        }
        this.url = url;
    }

    // Creates the table and adds any assignments made before it existed.
    public void createTable() {
        // TODO (HW8 week 2, feature h)
        throw new UnsupportedOperationException("Not implemented yet.");
    }

    // Adds a mission to each agent's history; one already there is left alone. Uses the caller's
    // connection, so the history is saved or rolled back together with the mission.
    void record(Connection connection, int missionId, int[] agentIds) throws SQLException {
        // TODO (HW8 week 2, feature h)
        throw new UnsupportedOperationException("Not implemented yet.");
    }

    // Every mission the agent has been assigned to, in mission ID order.
    public List<MissionHistoryEntry> findForAgent(int agentId) {
        // TODO (HW8 week 2, feature h)
        throw new UnsupportedOperationException("Not implemented yet.");
    }
}
