package org.controller;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.function.Executable;
import org.junit.jupiter.api.io.TempDir;
import org.managers.AgentManager;
import org.managers.AuditLogManager;
import org.managers.BriefManager;
import org.managers.FacilityManager;
import org.managers.MissionManager;
import org.managers.SqliteUserAccountStore;
import org.model.AgentStatus;
import org.model.RecordType;
import org.model.UserAccount;

import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.DriverManager;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

// Agent status through the shared controller and a real database.
@Disabled("HW8 week 2: agent status (feature g)")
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

    private Map<String, String> missionForm(String title, String agentIds) {
        return Map.of("title", title, "facilityId", String.valueOf(facilityId), "agentIds", agentIds);
    }

    private int createAgent(String name, String status) {
        return controller.createRecord(RecordType.AGENT, agentForm(name, status), admin);
    }

    private int createMission(String title, String agentIds) {
        return controller.createRecord(RecordType.MISSION, missionForm(title, agentIds), admin);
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
        int missionId = createMission("Recon", "");
        for (String status : new String[]{"Inactive", "Dead"}) {
            String agentId = String.valueOf(createAgent("Agent " + status, status));

            assertRejected(status, () -> createMission("Blocked", agentId));
            assertRejected(status, () -> controller.updateRecord(
                    RecordType.MISSION, missionId, missionForm("Recon", agentId), admin));
        }
        assertEquals("1. Recon", controller.listRecords(RecordType.MISSION));
        assertEquals("", controller.formValues(RecordType.MISSION, missionId).get("agentIds"));
    }

    @Test
    void becomingInactiveOrDeadEndsOnlyThatAgentsAssignments() {
        for (String status : new String[]{"Inactive", "Dead"}) {
            int leaving = createAgent("Leaving", "Active");
            int staying = createAgent("Staying", "Active");
            int missionId = createMission("Recon", leaving + "," + staying);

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
}
