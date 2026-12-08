package org.managers;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.model.MissionHistoryEntry;
import org.model.Mission.MissionRuleId;

import java.nio.file.Path;
import java.sql.DriverManager;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class MissionHistoryStoreTest {

    @TempDir
    Path directory;

    // A database with agent 1, missions 1 (Recon) and 2 (Sandtrap), and agent 1 assigned to mission 1.
    private String databaseWithOneAssignment() throws Exception {
        String url = "jdbc:sqlite:" + directory.resolve("history.db");
        new FacilityManager(url).createTable();
        new AgentManager(url).createTable();
        new BriefManager(url).createTable();
        new MissionManager(url).createTable();
        int facilityId = new FacilityManager(url).addRecord("Rose Garden", "RG").getId();
        new AgentManager(url).addRecord("Ghost", "1990-01-01", null, null, facilityId);
        try (var connection = DriverManager.getConnection(url); var statement = connection.createStatement()) {
            statement.execute("INSERT INTO missions (title, facilityId, ruleId) VALUES ('Recon', " + facilityId
                    + ", 1), ('Sandtrap', " + facilityId + ", 1)");
            statement.execute("INSERT INTO j_mission_agents (missionId, agentId) VALUES (1, 1)");
        }
        return url;
    }

    @Test
    void databaseUrlIsRequired() {
        assertThrows(IllegalArgumentException.class, () -> new MissionHistoryStore(null));
        assertThrows(IllegalArgumentException.class, () -> new MissionHistoryStore(" "));
        assertDoesNotThrow(() -> new MissionHistoryStore("jdbc:sqlite::memory:"));
    }

    @Test
    void createTableAddsEarlierAssignmentsOnce() throws Exception {
        MissionHistoryStore history = new MissionHistoryStore(databaseWithOneAssignment());

        history.createTable();
        history.createTable();

        assertEquals(List.of(new MissionHistoryEntry(1, "Recon", true)), history.findForAgent(1));
        assertEquals(List.of(), history.findForAgent(99));
    }

    @Test
    void missionManagersOwnAssignmentWritesAlsoRecordHistory() throws Exception {
        String url = databaseWithOneAssignment();
        MissionManager missions = new MissionManager(url);
        MissionHistoryStore history = new MissionHistoryStore(url);
        history.createTable(); // adds the assignment made with plain SQL above

        int created = missions.addRecord("Overwatch", new int[0], new int[]{1}, 1, MissionRuleId.MOSCOW, true).getId();
        missions.replaceAssignments(1, new int[0], new int[0]);

        assertEquals(List.of(new MissionHistoryEntry(1, "Recon", false),
                new MissionHistoryEntry(created, "Overwatch", true)), history.findForAgent(1));
    }

    @Test
    void recordFollowsTheCallersTransactionAndSkipsDuplicates() throws Exception {
        String url = databaseWithOneAssignment();
        MissionHistoryStore history = new MissionHistoryStore(url);
        history.createTable();

        try (var connection = DriverManager.getConnection(url)) {
            connection.setAutoCommit(false);
            history.record(connection, 2, new int[]{1});
            connection.rollback();
            history.record(connection, 1, new int[]{1});
            connection.commit();
        }
        assertEquals(List.of(new MissionHistoryEntry(1, "Recon", true)), history.findForAgent(1));

        try (var connection = DriverManager.getConnection(url)) {
            history.record(connection, 2, new int[]{1});
        }
        assertEquals(List.of(new MissionHistoryEntry(1, "Recon", true),
                new MissionHistoryEntry(2, "Sandtrap", false)), history.findForAgent(1));
    }
}
