package org.controller;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.function.Executable;
import org.junit.jupiter.api.io.TempDir;
import org.managers.AgentManager;
import org.managers.AuditLogManager;
import org.managers.BriefManager;
import org.managers.FacilityManager;
import org.managers.MissionManager;
import org.managers.RecordEditor;
import org.managers.SqliteRecordStore;
import org.managers.SqliteUserAccountStore;
import org.model.AgentStatus;
import org.model.Mission;
import org.model.MissionHistoryEntry;
import org.model.RecordType;
import org.model.UserAccount;
import org.model.Mission.MissionRuleId;

import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.DriverManager;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

// Agent status through the shared controller and a real database.
class AgentStatusIntegrationTest {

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

    private int createMission(String title, String agentIds, int ruleId, boolean active) {
        return controller.createRecord(RecordType.MISSION, missionForm(title, agentIds, ruleId, active), admin);
    }

    // Checks the message too, so a save that fails for another reason does not count.
    private static void assertRejected(String message, Executable action) {
        String error = assertThrows(IllegalArgumentException.class, action).getMessage();
        assertTrue(error.contains(message), error);
    }

    @Test
    void statusIsSavedShownAndFilledIntoTheEditForm() {
        int id = createAgent("Ghost", "Inactive");

        assertEquals("Inactive", controller.formValues(RecordType.AGENT, id).get("status"));
        assertTrue(controller.readRecord(RecordType.AGENT, id, admin).contains("Status: Inactive"));
    }

    @Test
    void unknownStatusIsRejected() {
        assertRejected("Status must be one of", () -> createAgent("Ghost", "Retired"));
    }

    @Test
    void agentWithADateOfDeathMustBeDead() {
        Map<String, String> form = Map.of("name", "Ghost", "dateOfBirth", "1990-01-01",
                "dateOfDeath", "2020-01-01", "facilityId", String.valueOf(facilityId), "status", "Active");

        assertRejected("date of death must be Dead", () -> controller.createRecord(RecordType.AGENT, form, admin));
    }

    @Test
    void inactiveAndDeadAgentsCannotJoinANewOrExistingMission() {
        int missionId = createMission("Recon", "", MissionRuleId.MOSCOW, true);
        for (String status : new String[]{"Inactive", "Dead"}) {
            String agentId = String.valueOf(createAgent("Agent " + status, status));

            assertRejected(status, () -> createMission("Blocked", agentId, MissionRuleId.MOSCOW, true));
            assertRejected(status, () -> controller.updateRecord(
                    RecordType.MISSION, missionId, missionForm("Recon", agentId, MissionRuleId.MOSCOW, true), admin));
        }
        assertEquals("1. Recon", controller.listRecords(RecordType.MISSION));
        assertEquals("", controller.formValues(RecordType.MISSION, missionId).get("agentIds"));
    }

    @Test
    void becomingInactiveOrDeadEndsOnlyThatAgentsAssignments() {
        for (String status : new String[]{"Inactive", "Dead"}) {
            int leaving = createAgent("Leaving", "Active");
            int staying = createAgent("Staying", "Active");
            int missionId = createMission("Recon", leaving + "," + staying, MissionRuleId.MOSCOW, true);

            controller.updateRecord(RecordType.AGENT, leaving, agentForm("Leaving", status), admin);

            assertEquals(String.valueOf(staying),
                    controller.formValues(RecordType.MISSION, missionId).get("agentIds"));
        }
    }

    @Test
    void importedAgentsGetADefaultStatus() throws Exception {
        Path file = directory.resolve("agents.tsv");
        Files.writeString(file, "Name\tDateOfBirth\tDateOfDeath\tNotes\tFacilityID\n"
                + "Ghost\t1990-01-01\t\t\t" + facilityId + "\n"
                + "Mirage\t1990-01-01\t2020-01-01\t\t" + facilityId + "\n");

        assertEquals(2, controller.importRecords(RecordType.AGENT, file, admin));

        assertEquals("Active", controller.formValues(RecordType.AGENT, 1).get("status"));
        assertEquals("Dead", controller.formValues(RecordType.AGENT, 2).get("status"));
    }

    @Test
    void agentsSavedBeforeStatusExistedGetADefaultStatus() throws Exception {
        String oldUrl = "jdbc:sqlite:" + directory.resolve("old.db");
        try (var connection = DriverManager.getConnection(oldUrl); var statement = connection.createStatement()) {
            statement.execute("CREATE TABLE agents (id INTEGER PRIMARY KEY, name TEXT NOT NULL, "
                    + "dateOfBirth DATE NOT NULL, dateOfDeath DATE, notes TEXT, facilityId INTEGER)");
            statement.execute("INSERT INTO agents VALUES (1, 'Ghost', '1990-01-01', NULL, NULL, 1), "
                    + "(2, 'Mirage', '1990-01-01', '2020-01-01', NULL, 1)");
        }
        AgentManager agents = new AgentManager(oldUrl);

        agents.createTable();
        agents.createTable(); // running it again changes nothing

        assertEquals(AgentStatus.ACTIVE, agents.getRecords("id", "1").get(0).getStatus());
        assertEquals(AgentStatus.DEAD, agents.getRecords("id", "2").get(0).getStatus());
        // The status has to come from the new column, not only from the date of death.
        assertTrue(agents.updateRecord("id", "1", "status", "Inactive"));
        agents.createTable();
        assertEquals(AgentStatus.INACTIVE, agents.getRecords("id", "1").get(0).getStatus());
    }

    private int count(String sql) throws Exception {
        try (var connection = DriverManager.getConnection(url); var statement = connection.createStatement();
             var result = statement.executeQuery(sql)) {
            return result.getInt(1);
        }
    }

    // The controller checks the status before it saves. If another save makes the agent Inactive in
    // between, the mission save must still be rejected, so every write path checks again inside its
    // own transaction and saves nothing.
    @Test
    void statusIsCheckedAgainInsideTheSaveTransaction() throws Exception {
        int ghost = createAgent("Ghost", "Active");
        int recon = createMission("Recon", "", MissionRuleId.MOSCOW, true);
        assertTrue(new AgentManager(url).updateRecord("id", String.valueOf(ghost), "status", "Inactive"));
        SqliteRecordStore store = new SqliteRecordStore(url);
        MissionManager missions = new MissionManager(url);
        int[] none = new int[0];
        int[] withGhost = {ghost};
        String rule = "Agent Ghost is Inactive and cannot be assigned to a mission.";

        assertRejected(rule, () -> store.create(new Mission(1, "Overwatch", none, withGhost, facilityId, MissionRuleId.MOSCOW, true),
                new RecordEditor.AuditEvent("boss", "CREATE", RecordType.MISSION, LocalDateTime.now())));
        assertRejected(rule, () -> store.update(recon, new Mission(recon, "Recon", none, withGhost, facilityId, MissionRuleId.LONDON, true),
                new RecordEditor.AuditEvent("boss", "UPDATE", RecordType.MISSION, LocalDateTime.now())));
        assertRejected(rule, () -> missions.replaceAssignments(recon, none, withGhost));
        assertRejected(rule, () -> missions.addRecord("Sandtrap", none, withGhost, facilityId, MissionRuleId.LONDON, true));

        assertEquals(1, count("SELECT COUNT(*) FROM missions"));
        assertEquals(0, count("SELECT COUNT(*) FROM j_mission_agents"));
        assertEquals(0, count("SELECT COUNT(*) FROM agent_mission_history"));
        assertEquals("Recon", controller.formValues(RecordType.MISSION, recon).get("title"));
    }

    // An older database can have an agent with a date of death still assigned to a mission. Adding the
    // status column makes that agent Dead, so setup keeps the mission in their history and then
    // removes the current assignment. Active agents keep theirs.
    @Test
    void deadAgentsFromAnOlderDatabaseLoseCurrentAssignmentsButKeepHistory() throws Exception {
        url = "jdbc:sqlite:" + directory.resolve("old-missions.db");
        try (var connection = DriverManager.getConnection(url); var statement = connection.createStatement()) {
            statement.execute("CREATE TABLE agents (id INTEGER PRIMARY KEY, name TEXT NOT NULL, "
                    + "dateOfBirth DATE NOT NULL, dateOfDeath DATE, notes TEXT, facilityId INTEGER)");
            statement.execute("INSERT INTO agents VALUES (1, 'Ghost', '1990-01-01', NULL, NULL, 1), "
                    + "(2, 'Mirage', '1990-01-01', '2020-01-01', NULL, 1)");
            statement.execute("CREATE TABLE missions (id INTEGER PRIMARY KEY, title TEXT NOT NULL, "
                    + "facilityId INTEGER NOT NULL)");
            statement.execute("CREATE TABLE j_mission_agents (missionId INTEGER, agentId INTEGER, "
                    + "PRIMARY KEY (missionId, agentId))");
            statement.execute("INSERT INTO missions VALUES (1, 'Recon', 1)");
            statement.execute("INSERT INTO j_mission_agents VALUES (1, 1), (1, 2)");
        }
        AgentManager agents = new AgentManager(url);

        agents.createTable(); // the order the program uses: agents first, then missions
        new MissionManager(url).createTable();
        new MissionManager(url).createTable(); // running it again changes nothing

        assertEquals(List.of(new MissionHistoryEntry(1, "Recon", false)), agents.getMissionHistory(2));
        assertEquals(List.of(new MissionHistoryEntry(1, "Recon", true)), agents.getMissionHistory(1));
        assertEquals(1, count("SELECT COUNT(*) FROM j_mission_agents"));
    }
}
