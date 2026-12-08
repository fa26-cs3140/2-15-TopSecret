package org.managers;

import org.model.AgentStatus;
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

    // Creates the table and adds any assignments made before it existed. Then removes the current
    // assignments of agents who cannot be assigned (such as agents an older database had with a date
    // of death, which become Dead when the status column is added); those missions stay in history.
    public void createTable() {
        try (Connection connection = DriverManager.getConnection(url); Statement statement = connection.createStatement()) {
            statement.execute("CREATE TABLE IF NOT EXISTS agent_mission_history ("
                    + "agentId INTEGER NOT NULL REFERENCES agents(id) ON DELETE CASCADE, "
                    + "missionId INTEGER NOT NULL REFERENCES missions(id) ON DELETE CASCADE, "
                    + "PRIMARY KEY (agentId, missionId))");
            statement.execute("INSERT OR IGNORE INTO agent_mission_history (agentId, missionId) "
                    + "SELECT agentId, missionId FROM j_mission_agents");
            if (agentsHaveStatus(statement)) {
                statement.execute("DELETE FROM j_mission_agents WHERE agentId IN (SELECT id FROM agents "
                        + "WHERE status <> '" + AgentStatus.ACTIVE.getLabel() + "')");
            }
        } catch (SQLException failure) {
            throw new IllegalStateException("Unable to create the mission history table.", failure);
        }
    }

    // False when the agents table has not been set up yet, so there are no statuses to check.
    private static boolean agentsHaveStatus(Statement statement) throws SQLException {
        try (ResultSet column = statement.executeQuery(
                "SELECT 1 FROM pragma_table_info('agents') WHERE name = 'status'")) {
            return column.next();
        }
    }

    // Adds a mission to each agent's history; one already there is left alone. Uses the caller's
    // connection, so the history is saved or rolled back together with the mission.
    // Callers write the assignments first, so this transaction already holds SQLite's write lock:
    // no other save can change an agent's status between this check and the commit.
    void record(Connection connection, int missionId, int[] agentIds) throws SQLException {
        requireAssignable(connection, agentIds);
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

    // Rechecks each agent's saved status inside the caller's transaction. The web and terminal check
    // it before saving too, but the agent may have been made Inactive or Dead since then.
    // Throws IllegalArgumentException naming the first agent who cannot be assigned.
    private static void requireAssignable(Connection connection, int[] agentIds) throws SQLException {
        try (PreparedStatement select = connection.prepareStatement("SELECT name, status FROM agents "
                + "WHERE id = ? AND status <> '" + AgentStatus.ACTIVE.getLabel() + "'")) {
            for (int agentId : agentIds) {
                select.setInt(1, agentId);
                try (ResultSet agent = select.executeQuery()) {
                    if (agent.next()) {
                        throw new IllegalArgumentException("Agent " + agent.getString(1) + " is "
                                + agent.getString(2) + " and cannot be assigned to a mission.");
                    }
                }
            }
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
