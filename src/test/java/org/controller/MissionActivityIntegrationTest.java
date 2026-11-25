package org.controller;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.managers.*;
import org.model.RecordType;
import org.model.UserAccount;

import java.nio.file.Path;
import java.sql.DriverManager;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

@org.junit.jupiter.api.Disabled("Acceptance contract pending implementation")
class MissionActivityIntegrationTest {
    @TempDir Path directory;

    @Test
    void inactiveMissionsRejectAgentsButAcceptBriefsAndRetainPastHistory() throws Exception {
        String url = "jdbc:sqlite:" + directory.resolve("agency.db");
        var facilities = new FacilityManager(url);
        facilities.createTable();
        int facility = facilities.addRecord("HQ", "HQ", 1).getId();
        var agents = new AgentManager(url);
        agents.createTable();
        int agent = agents.addRecord("Ghost", "1990-01-01", null, null, facility).getId();
        var briefs = new BriefManager(url);
        briefs.createTable();
        var missions = new MissionManager(url);
        missions.createTable();
        var admin = new UserAccount("admin", true);
        new SqliteUserAccountStore(url).addUser(admin);
        var controller = new AppController(briefs, agents, missions, facilities, new AuditLogManager(url));
        assertThrows(IllegalArgumentException.class, () -> controller.createRecord(RecordType.MISSION,
                Map.of("title", "Invalid", "facilityId", String.valueOf(facility), "ruleId", "1",
                        "active", "false", "agentIds", String.valueOf(agent)), admin));
        assertTrue(missions.getRecords("id", "%").isEmpty());
        int id = controller.createRecord(RecordType.MISSION, Map.of("title", "Recon", "facilityId",
                String.valueOf(facility), "ruleId", "1", "active", "true", "agentIds", String.valueOf(agent)), admin);
        assertTrue(missions.updateRecord("id", String.valueOf(id), "active", "0"));
        assertArrayEquals(new int[0], missions.getRecords("id", String.valueOf(id)).getFirst().getAgentIds());
        assertFalse(agents.getMissionHistory(agent).getFirst().current());
        assertThrows(IllegalArgumentException.class, () -> missions.replaceAssignments(id, new int[0], new int[]{agent}));
        controller.createMissionBrief(id, Map.of("title", "Allowed brief", "date", "2026-12-08", "text", "Notes"), admin);
        assertEquals(1, missions.getRecords("id", String.valueOf(id)).getFirst().getBriefIds().length);
        assertFalse(missions.getRecords("id", String.valueOf(id)).getFirst().isActive());
        int second = controller.createRecord(RecordType.MISSION, Map.of("title", "Second", "facilityId",
                String.valueOf(facility), "ruleId", "2", "active", "true", "agentIds", String.valueOf(agent)), admin);
        assertTrue(agents.updateRecord("id", String.valueOf(agent), "status", "Inactive"));
        assertArrayEquals(new int[0], missions.getRecords("id", String.valueOf(second)).getFirst().getAgentIds());
        assertTrue(agents.getMissionHistory(agent).stream().noneMatch(org.model.MissionHistoryEntry::current));
    }

    @Test
    void oldMissionDatabaseMigratesRulesAndStatusWithoutLosingRecords() throws Exception {
        String url = "jdbc:sqlite:" + directory.resolve("legacy.db");
        new FacilityManager(url).createTable();
        new AgentManager(url).createTable();
        new BriefManager(url).createTable();
        try (var c = DriverManager.getConnection(url); var s = c.createStatement()) {
            s.execute("CREATE TABLE missions (id INTEGER PRIMARY KEY, title TEXT NOT NULL, facilityId INTEGER NOT NULL)");
            s.execute("INSERT INTO missions VALUES (7, 'Legacy mission', 1)");
        }
        var missions = new MissionManager(url);
        missions.createTable();
        missions.createTable();
        var mission = missions.getRecords("id", "7").getFirst();
        assertEquals("Legacy mission", mission.getTitle());
        assertEquals(1, mission.getMissionRule());
        assertTrue(mission.isActive());
    }
}
