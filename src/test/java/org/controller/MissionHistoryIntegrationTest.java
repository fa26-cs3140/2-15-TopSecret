package org.controller;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.managers.AgentManager;
import org.managers.AuditLogManager;
import org.managers.BriefManager;
import org.managers.FacilityManager;
import org.managers.MissionManager;
import org.managers.SqliteUserAccountStore;
import org.model.MissionHistoryEntry;
import org.model.RecordType;
import org.model.UserAccount;
import org.model.Mission.MissionRuleId;

import java.nio.file.Path;
import java.sql.DriverManager;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

// Mission history through the shared controller and a real database.
class MissionHistoryIntegrationTest {

    @TempDir
    Path directory;

    private final UserAccount admin = new UserAccount("boss", true);
    private String url;
    private AppController controller;
    private int facilityId;

    @BeforeEach
    void setUp() {
        url = "jdbc:sqlite:" + directory.resolve("records.db");
        FacilityManager facilities = new FacilityManager(url);
        AgentManager agents = new AgentManager(url);
        BriefManager briefs = new BriefManager(url);
        MissionManager missions = new MissionManager(url);
        facilities.createTable();
        agents.createTable();
        briefs.createTable();
        missions.createTable();
        facilityId = facilities.addRecord("Rose Garden", "RG").getId();
        new SqliteUserAccountStore(url).addUser(admin); // audit entries refer to a saved user
        controller = new AppController(briefs, agents, missions, facilities, new AuditLogManager(url));
    }

    private Map<String, String> agentForm(String name, String status) {
        return Map.of("name", name, "dateOfBirth", "1990-01-01", "facilityId", String.valueOf(facilityId),
                "status", status);
    }

    private Map<String, String> missionForm(String title, String agentIds, int ruleId, boolean active) {
        return Map.of("title", title, "facilityId", String.valueOf(facilityId), 
                "agentIds", agentIds, "ruleId", String.valueOf(ruleId), "active", active ? "1" : "0");
    }

    private int createAgent(String name, String status) {
        return controller.createRecord(RecordType.AGENT, agentForm(name, status), admin);
    }

    // TODO: These need ruleIds and activity
    private int createMission(String title, String agentIds, int ruleId, boolean active) {
        return controller.createRecord(RecordType.MISSION, missionForm(title, agentIds, ruleId, active), admin);
    }

    @Test
    void agentNeverAssignedHasNoHistory() {
        assertEquals(List.of(), controller.missionHistory(createAgent("Ghost", "Active")));
    }

    @Test
    void removedAgentKeepsTheMissionAsPast() {
        int agentId = createAgent("Ghost", "Active");
        int recon = createMission("Recon", String.valueOf(agentId), MissionRuleId.MOSCOW, true);
        int sandtrap = createMission("Sandtrap", String.valueOf(agentId), MissionRuleId.MOSCOW, true);

        controller.updateRecord(RecordType.MISSION, recon, missionForm("Recon", "", MissionRuleId.MOSCOW, true), admin);

        assertEquals(List.of(new MissionHistoryEntry(recon, "Recon", false),
                new MissionHistoryEntry(sandtrap, "Sandtrap", true)), controller.missionHistory(agentId));
    }

    @Test
    void savingAMissionAgainOrRejoiningItAddsNoDuplicate() {
        int agentId = createAgent("Ghost", "Active");
        int missionId = createMission("Recon", String.valueOf(agentId), MissionRuleId.MOSCOW, true);

        for (String agents : new String[]{String.valueOf(agentId), "", String.valueOf(agentId)}) {
            controller.updateRecord(RecordType.MISSION, missionId, missionForm("Recon", agents, MissionRuleId.MOSCOW, true), admin);
        }

        assertEquals(List.of(new MissionHistoryEntry(missionId, "Recon", true)),
                controller.missionHistory(agentId));
    }

    @Test
    void historyIsKeptWhenAStatusChangeEndsTheAssignment() {
        int agentId = createAgent("Ghost", "Active");
        int missionId = createMission("Recon", String.valueOf(agentId), MissionRuleId.MOSCOW, true);

        controller.updateRecord(RecordType.AGENT, agentId, agentForm("Ghost", "Inactive"), admin);

        assertEquals(List.of(new MissionHistoryEntry(missionId, "Recon", false)),
                controller.missionHistory(agentId));
    }

    @Test
    void agentDetailsIncludeTheHistoryForTheTerminal() {
        int agentId = createAgent("Ghost", "Active");
        int recon = createMission("Recon", String.valueOf(agentId), MissionRuleId.MOSCOW, true);
        createMission("Sandtrap", String.valueOf(agentId), MissionRuleId.MOSCOW, true);
        controller.updateRecord(RecordType.MISSION, recon, missionForm("Recon", "", MissionRuleId.MOSCOW, true), admin);

        assertTrue(controller.readRecord(RecordType.AGENT, agentId, admin)
                .contains("Mission history: Recon (past), Sandtrap (current)"));
    }

    @Test
    void historyIsNotSavedWhenTheMissionIsRolledBack() throws Exception {
        int agentId = createAgent("Ghost", "Active");
        try (var connection = DriverManager.getConnection(url); var statement = connection.createStatement()) {
            statement.execute("DROP TABLE audit_log"); // makes the last step of the save fail
        }

        assertThrows(IllegalArgumentException.class, () -> createMission("Recon", String.valueOf(agentId), MissionRuleId.MOSCOW, true));

        // Count the rows directly: the mission is gone, so a leftover row would not show up in the history.
        try (var connection = DriverManager.getConnection(url);
             var rows = connection.createStatement().executeQuery("SELECT COUNT(*) FROM agent_mission_history")) {
            assertEquals(0, rows.getInt(1));
        }
    }
}
