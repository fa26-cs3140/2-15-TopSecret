package org.view;

import org.controller.SessionManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.managers.*;
import org.model.Cipher;
import org.model.CipherKey;
import org.model.UserAccount;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.file.Path;
import java.sql.DriverManager;
import java.util.List;
import java.util.Scanner;

import static org.junit.jupiter.api.Assertions.*;

class TerminalRecordIntegrityIntegrationTest {

    @TempDir
    Path directory;

    private String url;
    private FacilityManager facilities;
    private BriefManager briefs;
    private AgentManager agents;
    private MissionManager missions;
    private UserAccountManager accounts;
    private AuditLogManager audit;
    private UserAccount loggedInAdmin;
    private final ByteArrayOutputStream output = new ByteArrayOutputStream();

    @BeforeEach
    void setUp() {
        url = "jdbc:sqlite:" + directory.resolve("agency.db");
        facilities = new FacilityManager(url);
        briefs = new BriefManager(url);
        agents = new AgentManager(url);
        missions = new MissionManager(url);
        briefs.createTable();
        agents.createTable();
        missions.createTable();
        String key = "abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789:";
        accounts = new UserAccountManager(url, new FileHandler(directory.toString()),
                new Cipher(new CipherKey(key + "\n" + key.substring(1) + key.charAt(0))));
        loggedInAdmin = accounts.createFirstUser("admin", "Secret1");
        audit = new AuditLogManager(url);
    }

    @Test
    void demotionBlocksCreationAndAuditReviewInAnExistingTerminalLogin() {
        AgencyInterface ui = ui("13\n3\n0\n6\n0\n");
        accounts.setUserAdmin("admin", false);

        ui.run();

        assertEquals(196, facilities.getCountries().size());
        assertTrue(output.toString().contains("Invalid selection"));
        assertFalse(output.toString().contains("6. Review audit log"));
        assertTrue(audit.getAuditLog().stream().noneMatch(entry -> entry.getAction().equals("CREATE")));
    }

    @Test
    void demotionDuringCreationIsCheckedAgainBeforeTheTransaction() {
        // Demote after the Add selection but before the country name is returned.
        Readable input = new Readable() {
            private final java.util.Iterator<String> lines = List.of("13\n", "3\n", "Denied\n", "0\n", "0\n").iterator();

            @Override
            public int read(java.nio.CharBuffer target) {
                if (!lines.hasNext()) {
                    return -1;
                }
                String line = lines.next();
                if (line.equals("Denied\n")) {
                    accounts.setUserAdmin("admin", false);
                }
                target.put(line);
                return line.length();
            }
        };
        AgencyInterface ui = new AgencyInterface(agents, facilities, briefs, accounts, missions, audit,
                loggedInAdmin, new Scanner(input), new PrintStream(output));

        assertDoesNotThrow(ui::run);

        assertNull(facilities.getCountry("Denied"));
        assertTrue(output.toString().contains("Only administrators"));
    }

    @Test
    void auditFailureRollsBackEveryTerminalContentTypeAndKeepsTheMenuUsable() throws Exception {
        int facility = facilities.addRecord("HQ", "HQ", 1).getId();
        briefs.addRecord("Existing brief", "2020-01-01", "Text");
        agents.addRecord("ghost", "1990-01-01", null, null, facility);
        try (var connection = DriverManager.getConnection(url); var statement = connection.createStatement()) {
            statement.execute("CREATE TRIGGER reject_create BEFORE INSERT ON audit_log "
                    + "BEGIN SELECT RAISE(ABORT, 'test'); END");
        }
        List<String> inputs = List.of(
                "1\n3\nDenied brief\n2020-01-01\nText\n0\n0\n",
                "2\n3\nDenied agent\n1990-01-01\n\n\n" + facility + "\n\n0\n0\n",
                "3\n3\nDenied HQ\nDHQ\n1\n0\n0\n",
                "4\n3\nDenied mission\nExisting brief\nghost\nHQ\n1\n0\n0\n",
                "13\n3\nDenied country\n0\n0\n");
        int i = 0;
        for (String input : inputs) {
            output.reset();
            assertDoesNotThrow(() -> ui(input).run());
            assertTrue(output.toString().contains("Unable to add"), "Missing failure message for input " + i + ":\n" + output);
            assertTrue(output.toString().contains("Exiting Top Secret"), "Menu did not exit for input " + i + ":\n" + output);
            i++;
        }
        
        assertEquals(1, briefs.getRecords("id", "%").size());
        assertEquals(1, agents.getRecords("id", "%").size());
        assertEquals(1, facilities.getRecords("id", "%").size());
        assertTrue(missions.getRecords("id", "%").isEmpty());
        assertEquals(196, facilities.getCountries().size());
        assertTrue(audit.getAuditLog().stream().noneMatch(entry -> entry.getAction().equals("CREATE")));
    }

    @Test
    void successfulTerminalCreatesPersistExactlyOneAuditEntryEach() {
        assertDoesNotThrow(() -> ui("13\n3\nTest islands\n0\n3\n3\nHQ\nHQ\n1\n0\n"
                + "1\n3\nNotes\n2020-01-01\nText\n0\n"
                + "2\n3\nghost\n1990-01-01\n\n\n1\n\n0\n"
                + "4\n3\nRecon\nNotes\nghost\nHQ\n1\n0\n0\n").run());

        var creates = audit.getAuditLog().stream().filter(entry -> entry.getAction().equals("CREATE")).toList();
        assertEquals(List.of("COUNTRY", "FACILITY", "BRIEF", "AGENT", "MISSION"),
                creates.stream().map(org.model.AuditLogEntry::getContentType).toList());
        assertTrue(creates.stream().allMatch(entry -> entry.getUsername().equals("admin")
                && Integer.parseInt(entry.getContentIdentifier()) > 0));
        assertEquals(1, missions.getRecords("id", "%").size());
        assertArrayEquals(new int[]{1}, missions.getRecords("id", "%").getFirst().getBriefIds());
        assertArrayEquals(new int[]{1}, missions.getRecords("id", "%").getFirst().getAgentIds());
    }

    @Test
    void malformedImportDoesNotLeaveAnEarlierValidRowOrAuditEntry() throws Exception {
        Path file = directory.resolve("briefs.tsv");
        java.nio.file.Files.writeString(file, "title\tdate\ttext\nGood\t2020-01-01\tText\nBad\tinvalid\tText\n");

        ui("1\n4\n" + file + "\n0\n0\n").run();

        assertTrue(briefs.getRecords("id", "%").isEmpty());
        assertTrue(audit.getAuditLog().stream().noneMatch(entry ->
                entry.getAction().equals("CREATE") || entry.getAction().equals("IMPORT")));
        assertFalse(output.toString().contains("TSV Successfully imported"));
    }

    @Test
    void importAuditFailureRollsBackAllRowsAndTheirCreateEvents() throws Exception {
        Path file = directory.resolve("briefs.tsv");
        java.nio.file.Files.writeString(file, "title\tdate\ttext\nFirst\t2020-01-01\tText\nSecond\t2020-01-02\tText\n");
        try (var connection = DriverManager.getConnection(url); var statement = connection.createStatement()) {
            statement.execute("CREATE TRIGGER reject_import BEFORE INSERT ON audit_log "
                    + "WHEN NEW.action = 'IMPORT' BEGIN SELECT RAISE(ABORT, 'test'); END");
        }

        ui("1\n4\n" + file + "\n0\n0\n").run();

        assertTrue(briefs.getRecords("id", "%").isEmpty());
        assertTrue(audit.getAuditLog().stream().noneMatch(entry -> entry.getAction().equals("CREATE")));
    }

    @Test
    void supportedImportsPersistEachRecordAndTheBatchAudit() throws Exception {
        Path briefFile = directory.resolve("briefs.tsv");
        Path facilityFile = directory.resolve("facilities.tsv");
        Path agentFile = directory.resolve("agents.tsv");
        java.nio.file.Files.writeString(briefFile, "title\tdate\ttext\nO'Brien\t2020-01-01\tText\n");
        java.nio.file.Files.writeString(facilityFile, "name\tabbreviation\tcountry\nHQ\tHQ\t1\nLegacy\tL\n\n");
        java.nio.file.Files.writeString(agentFile, "name\tbirth\tdeath\tnotes\tfacility\nghost\t1990-01-01\t\t\t1\n");

        ui("1\n4\n" + briefFile + "\n0\n3\n4\n" + facilityFile
                + "\n0\n2\n4\n" + agentFile + "\n0\n0\n").run();

        assertEquals("O'Brien", briefs.getRecords("id", "%").getFirst().getTitle());
        assertEquals(2, facilities.getRecords("id", "%").size());
        assertEquals(0, facilities.getRecords("name", "Legacy").getFirst().getCountryID());
        assertEquals(1, agents.getRecords("id", "%").size());
        assertNull(agents.getRecords("id", "%").getFirst().getDateOfDeath());
        var imports = audit.getAuditLog().stream().filter(entry -> entry.getAction().equals("IMPORT")).toList();
        assertEquals(List.of("1", "2", "1"), imports.stream().map(org.model.AuditLogEntry::getContentIdentifier).toList());
        assertEquals(4, audit.getAuditLog().stream().filter(entry -> entry.getAction().equals("CREATE")).count());
    }

    @Test
    void invalidForeignKeyRollsBackAnEarlierValidImportedAgent() throws Exception {
        facilities.addRecord("HQ", "HQ", 1);
        Path file = directory.resolve("agents.tsv");
        java.nio.file.Files.writeString(file, "name\tbirth\tdeath\tnotes\tfacility\n"
                + "first\t1990-01-01\t\t\t1\nsecond\t1990-01-01\t\t\t99999\n");

        ui("2\n4\n" + file + "\n0\n0\n").run();

        assertTrue(agents.getRecords("id", "%").isEmpty());
        assertTrue(audit.getAuditLog().stream().noneMatch(entry -> entry.getAction().equals("CREATE")));
    }

    private AgencyInterface ui(String input) {
        AgencyInterface ui = new AgencyInterface(agents, facilities, briefs, accounts, missions, audit,
                loggedInAdmin, new Scanner(input), new PrintStream(output));
        ui.enableSessionManagement(new SessionManager(accounts));
        return ui;
    }
    @Test
    void terminalEditingPersistsAuditedChangesAndRollsBackAnAuditFailure() throws Exception {
        int id = briefs.addRecord("Old", "2026-12-01", "Old text").getId();
        ui("1\n5\n" + id + "\nUpdated\n\nNew text\n0\n0\n").run();
        var saved = briefs.getRecords("id", String.valueOf(id)).getFirst();
        assertEquals("Updated", saved.getTitle());
        assertEquals("2026-12-01", saved.getDate());
        assertEquals("New text", saved.getText());
        assertEquals(1, audit.getAuditLog().stream().filter(e -> e.getAction().equals("UPDATE")
                && e.getContentType().equals("BRIEF") && e.getContentIdentifier().equals(String.valueOf(id))).count());
        try (var c = DriverManager.getConnection(url); var s = c.createStatement()) {
            s.execute("CREATE TRIGGER reject_edit BEFORE INSERT ON audit_log WHEN NEW.action = 'UPDATE' "
                    + "BEGIN SELECT RAISE(ABORT, 'test'); END");
        }
        ui("1\n5\n" + id + "\nRejected\n\nRejected text\n0\n0\n").run();
        assertEquals("Updated", briefs.getRecords("id", String.valueOf(id)).getFirst().getTitle());
        assertTrue(output.toString().contains("Unable to edit:"));
    }

    @Test
    void demotionDuringEditingPreventsTheSave() {
        int id = briefs.addRecord("Old", "2026-12-01", "Old text").getId();
        Readable input = new Readable() {
            private final java.util.Iterator<String> lines = List.of("1\n", "5\n", id + "\n", "Changed\n",
                    "\n", "New text\n", "0\n", "0\n").iterator();
            @Override public int read(java.nio.CharBuffer target) {
                if (!lines.hasNext()) return -1;
                String line = lines.next();
                if (line.equals("New text\n")) accounts.setUserAdmin("admin", false);
                target.put(line);
                return line.length();
            }
        };
        new AgencyInterface(agents, facilities, briefs, accounts, missions, audit, loggedInAdmin,
                new Scanner(input), new PrintStream(output)).run();
        assertEquals("Old", briefs.getRecords("id", String.valueOf(id)).getFirst().getTitle());
        assertTrue(output.toString().contains("Unable to edit:"));
    }

}
