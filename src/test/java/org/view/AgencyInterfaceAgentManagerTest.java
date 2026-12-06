package org.view;

import org.managers.AuditLogService;
import org.managers.UserAccountManager;
import org.model.UserAccount;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import org.managers.AgentManager;
import org.managers.BriefManager;
import org.managers.FacilityManager;
import org.managers.MissionManager;
import org.model.Agent;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.file.Path;
import java.util.List;
import java.util.Scanner;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class AgencyInterfaceAgentManagerTest {

    @TempDir
    Path tempDir;

    private AgentManager agentManager;
    private FacilityManager facilityManager;
    private BriefManager briefManager;
    private UserAccountManager userManager;
    private AuditLogService auditLog;

    private org.managers.SqliteAuditLogStore persistedAudit;

    private ByteArrayOutputStream output;

    private final UserAccount admin = new UserAccount("pat", true);

    private final UserAccount standard = new UserAccount("agent_7", false);

    @BeforeEach
    void setup() {
        String url = "jdbc:sqlite:" + tempDir.resolve("agents.db").toAbsolutePath();

        // Real managers sharing the same SQLite database
        facilityManager = new FacilityManager(url);
        agentManager = new AgentManager(url);
        this.createTables();

        // Mock unrelated dependencies
        briefManager = mock(BriefManager.class);
        userManager = mock(UserAccountManager.class);
        auditLog = mock(AuditLogService.class);

        persistedAudit = new org.managers.SqliteAuditLogStore(url);
        var accountStore = new org.managers.SqliteUserAccountStore(url);
        accountStore.addUser(admin);
        accountStore.addUser(standard);
        output = new ByteArrayOutputStream();
    }

    private void createTables()
    {
        facilityManager.createTable();
        agentManager.createTable();
        new org.managers.MissionManager(agentManager.getURL()).createTable(); // agent pages show mission history
    }


    private String run(UserAccount user, String input) {
        output.reset();
        when(userManager.getUser(user.getUsername())).thenReturn(user);

        AgencyInterface ui = new AgencyInterface(
                agentManager,
                facilityManager,
                briefManager,
                userManager,
                mock(MissionManager.class),
                auditLog,
                user,
                new Scanner(input),
                new PrintStream(output),
                new org.managers.SqliteRecordStore(agentManager.getURL())
        );

        ui.run();
        return output.toString();
    }

    private int createFacility() {
        return facilityManager
                .addRecord("Blackwood Annex", "BA", 1)
                .getId();
    }

    @Test
    void listsAgentsFromSQLite() {
        int facility1 = facilityManager.addRecord("Blackwood Annex", "BA", 1).getId();
        int facility2 = facilityManager.addRecord("Rose Garden", "RG", 1).getId();

        agentManager.addRecord("Vanguard", "1985-06-14", null, null, facility1);
        agentManager.addRecord("Ghost", "1992-11-22", null, null, facility2);

        String text = run(standard, "2\n1\n0\n0\n");

        assertTrue(text.contains("Vanguard"));
        assertTrue(text.contains("Ghost"));
    }

    @Test
    void readsAgentFromSQLiteAndLogsAction() {
        int facilityId = createFacility();

        Agent agent = agentManager.addRecord("Falcon", "1982-01-30", "2020-03-01", "Retired.", facilityId);

        String text = run(standard, "2\n2\n" + agent.getId() + "\n0\n0\n");

        assertTrue(text.contains("Name: Falcon"));
        assertTrue(text.contains("Date of birth: 1982-01-30"));
        assertTrue(text.contains("Date of death: 2020-03-01"));
        assertTrue(text.contains("Notes: Retired."));
        assertTrue(text.contains("Facility ID: " + facilityId));

        verify(auditLog).log("agent_7", "READ", "AGENT", String.valueOf(agent.getId()));
    }

    @Test
    void addingAgentThroughUIActuallyPersistsToSQLite() {
        int facilityId = createFacility();

        String text = run(
                admin,
                "2\n3\nJackal\n1991-02-11\n"
                        + "2024-01-01\nDouble agent.\n"
                        + facilityId + "\n\n0\n0\n"
        );

        assertTrue(text.contains("Added"));

        List<Agent> stored = agentManager.getRecords("name", "Jackal");

        assertEquals(1, stored.size());
        assertEquals("Jackal", stored.get(0).getName());
        assertEquals("1991-02-11", stored.get(0).getDateOfBirth());
        assertEquals("2024-01-01", stored.get(0).getDateOfDeath());
        assertEquals("Double agent.", stored.get(0).getNotes());
        assertEquals(facilityId, stored.get(0).getFacilityId());

        assertTrue(persistedAudit.getAll().stream().anyMatch(entry -> entry.getUsername().equals("pat")
                && entry.getAction().equals("CREATE") && entry.getContentType().equals("AGENT")
                && entry.getContentIdentifier().equals(String.valueOf(stored.get(0).getId()))));
    }

    @Test
    void newlyAddedAgentAppearsInList() {
        int facilityId = createFacility();

        String text = run(
                admin,
                "2\n3\nJackal\n1991-02-11\n\n\n"
                        + facilityId + "\n\n1\n0\n0\n"
        );

        assertTrue(text.contains("Jackal"));
    }

    // TODO: Ask Mike about this one, not sure exactly what the expected behavior is
    @Test
    void invalidFacilityIdDoesNotPersistAgent() {
        String text = run(
                admin,
                "2\n3\nOrphan\n1990-01-01\n\n\n999\n\n0\n0\n"
        );

        assertTrue(text.contains("Unable to add agent"));
        assertTrue(agentManager.getRecords("name", "Orphan").isEmpty());

        verify(auditLog, never()).log(anyString(), org.mockito.AdditionalMatchers.not(eq("LOGOUT")), anyString(), anyString());
    }

    @Test
    void emptyDatabaseDisplaysAppropriateMessage() {
        String text = run(standard, "2\n1\n0\n0\n");

        assertTrue(text.contains("No agents"));
    }

    @Test
    void standardUserCannotAddAgent() {
        String text = run(standard, "2\n3\n0\n0\n");

        assertTrue(text.contains("Invalid selection"));
        assertTrue(agentManager.getRecords("id", "%").isEmpty());

        verify(auditLog, never()).log(anyString(), org.mockito.AdditionalMatchers.not(eq("LOGOUT")), anyString(), anyString());
    }
}
