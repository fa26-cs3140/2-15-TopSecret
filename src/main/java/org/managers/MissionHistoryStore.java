package org.managers;

import org.model.MissionHistoryEntry;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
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
        try (Connection connection = DriverManager.getConnection(url); Statement statement = connection.createStatement()) {
            statement.execute("CREATE TABLE IF NOT EXISTS agent_mission_history ("
                    + "agentId INTEGER NOT NULL REFERENCES agents(id) ON DELETE CASCADE, "
                    + "missionId INTEGER NOT NULL REFERENCES missions(id) ON DELETE CASCADE, "
                    + "PRIMARY KEY (agentId, missionId))");
            statement.execute("INSERT OR IGNORE INTO agent_mission_history (agentId, missionId) "
                    + "SELECT agentId, missionId FROM j_mission_agents");
        } catch (SQLException failure) {
            throw new IllegalStateException("Unable to create the mission history table.", failure);
        }
    }

    // Adds a mission to each agent's history; one already there is left alone. Uses the caller's
    // connection, so the history is saved or rolled back together with the mission.
    void record(Connection connection, int missionId, int[] agentIds) throws SQLException {
        try (PreparedStatement insert = connection.prepareStatement(
                "INSERT OR IGNORE INTO agent_mission_history (agentId, missionId) VALUES (?, ?)")) {
            for (int agentId : agentIds) {
                insert.setInt(1, agentId);
                insert.setInt(2, missionId);
                insert.addBatch();
            }
            insert.executeBatch();
        }
    }

    // Every mission the agent has been assigned to, in mission ID order.
    // A mission is current while the agent is still assigned to it.
    public List<MissionHistoryEntry> findForAgent(int agentId) {
        String sql = "SELECT m.id, m.title, EXISTS (SELECT 1 FROM j_mission_agents j "
                + "WHERE j.missionId = h.missionId AND j.agentId = h.agentId) AS current "
                + "FROM agent_mission_history h JOIN missions m ON m.id = h.missionId "
                + "WHERE h.agentId = ? ORDER BY m.id";
        List<MissionHistoryEntry> history = new ArrayList<>();
        try (Connection connection = DriverManager.getConnection(url);
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, agentId);
            try (ResultSet rows = statement.executeQuery()) {
                while (rows.next()) {
                    history.add(new MissionHistoryEntry(rows.getInt(1), rows.getString(2), rows.getBoolean(3)));
                }
            }
        } catch (SQLException failure) {
            throw new IllegalStateException("Unable to read the mission history.", failure);
        }
        return history;
    }
}
