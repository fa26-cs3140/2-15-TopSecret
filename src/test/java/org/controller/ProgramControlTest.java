package org.controller;

import org.managers.AuditLogManager;
import org.managers.FileHandler;
import org.managers.UserAccountManager;
import org.junit.jupiter.api.Test;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import org.managers.*;

public class ProgramControlTest {
    private static final String ORIGINAL =
            "abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ1234567890";

    private static final String CIPHERED =
            "bcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ1234567890a";

    // Helper method: Create a new ProgramControl instance using mocks
    private ProgramControl createControl(FileHandler fileHandler) {
        return new ProgramControl(
                fileHandler,
                mock(BriefManager.class),
                mock(AgentManager.class),
                mock(FacilityManager.class),
                mock(AuditLogManager.class),
                mock(UserAccountManager.class),
                mock(MissionManager.class)
        );
    }

    // mock FileHandler to test ProgramControl by itself
    @Test
    void getAvailableFilesReturnsFiles() {
        FileHandler fileHandler = mock(FileHandler.class);

        when(fileHandler.getAvailableFiles())
                .thenReturn(List.of("carnivore.txt", "cointelpro.txt"));

        ProgramControl control = createControl(fileHandler);
        List<String> result = control.getAvailableFiles();

        assertEquals(
                List.of("carnivore.txt", "cointelpro.txt"),
                result
        );

        verify(fileHandler).getAvailableFiles();
    }

    @Test
    void defaultKeyReturnsReadableText() {
        FileHandler fileHandler = mock(FileHandler.class);

        when(fileHandler.readFile("key.txt"))
                .thenReturn(ORIGINAL + "\n" + CIPHERED);

        when(fileHandler.readFile("secret.txt"))
                .thenReturn("Hello World!");

        ProgramControl control = createControl(fileHandler);
        String result = control.getFileContents("secret.txt");

        assertEquals("Hello World!", result);
    }

    @Test
    void alternateKeyDeciphersContents() {
        FileHandler fileHandler = mock(FileHandler.class);

        when(fileHandler.readFile("key.txt"))
                .thenReturn(ORIGINAL + "\n" + CIPHERED);

        when(fileHandler.readFile("secret.txt"))
                .thenReturn("bcd");

        ProgramControl control = createControl(fileHandler);
        String result = control.getFileContents("secret.txt", 1);

        assertEquals("abc", result);
    }

    // Make sure errors are handled correctly
    @Test
    void missingFileReturnsNull() {
        FileHandler fileHandler = mock(FileHandler.class);

        when(fileHandler.readFile("key.txt"))
                .thenReturn(ORIGINAL + "\n" + CIPHERED);

        when(fileHandler.readFile("missing.txt"))
                .thenReturn(null);

        ProgramControl control = createControl(fileHandler);

        assertNull(control.getFileContents("missing.txt"));
    }

    @Test
    void missingKeyReturnsNull() {
        FileHandler fileHandler = mock(FileHandler.class);

        when(fileHandler.readFile("key.txt"))
                .thenReturn(null);

        ProgramControl control = createControl(fileHandler);

        assertNull(control.getFileContents("secret.txt"));
    }

    @Test
    void invalidKeyIndexThrowsException() {
        FileHandler fileHandler = mock(FileHandler.class);

        when(fileHandler.readFile("key.txt"))
                .thenReturn(ORIGINAL + "\n" + CIPHERED);

        ProgramControl control = createControl(fileHandler);

        assertThrows(
                IllegalArgumentException.class,
                () -> control.getFileContents("secret.txt", 10)
        );
    }

    @Test
    void nullFileHandlerThrowsException() {
        assertThrows(
                IllegalArgumentException.class,
                () -> createControl(null)
        );
    }

    private ProgramControl controlWithAccounts(UserAccountManager accounts) {
        ProgramControl control = spy(new ProgramControl(
                mock(FileHandler.class),
                mock(BriefManager.class),
                mock(AgentManager.class),
                mock(FacilityManager.class),
                mock(AuditLogManager.class),
                accounts,
                mock(MissionManager.class)
        ));

        // Web startup tests do not need real messaging persistence.
        doReturn(mock(MessageWebHandler.class))
                .when(control)
                .createMessageWebHandler();

        return control;
    }

    @Test
    void loadTestDataImportsOnlyEmptyTables() throws Exception {
        BriefManager briefs = mock(BriefManager.class);
        AgentManager agents = mock(AgentManager.class);
        FacilityManager facilities = mock(FacilityManager.class);
        when(briefs.getRecords("id", "%")).thenReturn(List.of(mock(org.model.Brief.class)));
        when(agents.getRecords("id", "%")).thenReturn(List.of());
        when(facilities.getRecords("id", "%")).thenReturn(List.of());
        when(agents.getTableName()).thenReturn("agents");
        when(facilities.getTableName()).thenReturn("facilities");

        new ProgramControl(mock(FileHandler.class), briefs, agents, facilities, mock(AuditLogManager.class),
                mock(UserAccountManager.class), mock(MissionManager.class)).loadTestData();

        org.mockito.InOrder order = inOrder(facilities, agents);
        order.verify(facilities).importTSV("data/facilities.tsv", "facilities", "data", "mission_database.db");
        order.verify(agents).importTSV("data/agents.tsv", "agents", "data", "mission_database.db");
        verify(briefs, never()).importTSV(anyString(), anyString(), anyString(), anyString());
    }

    @Test
    void loadTestDataKeepsGoingWhenOneImportFails() throws Exception {
        BriefManager briefs = mock(BriefManager.class);
        AgentManager agents = mock(AgentManager.class);
        when(agents.getRecords("id", "%")).thenReturn(List.of());
        when(briefs.getRecords("id", "%")).thenReturn(List.of());
        when(agents.importTSV(anyString(), any(), anyString(), anyString())).thenThrow(new java.io.IOException("missing"));

        new ProgramControl(mock(FileHandler.class), briefs, agents, mock(FacilityManager.class), mock(AuditLogManager.class),
                mock(UserAccountManager.class), mock(MissionManager.class)).loadTestData();

        verify(briefs).importTSV(eq("data/briefs.tsv"), any(), eq("data"), eq("mission_database.db"));
    }

    @Test
    void webViewDoesNotStartWithoutAccounts() {
        UserAccountManager accounts = mock(UserAccountManager.class);
        when(accounts.hasUsers()).thenReturn(false);

        assertNull(controlWithAccounts(accounts).startWeb(3013));
    }

    @Test
    void webViewStartsWhenAccountsExist() {
        UserAccountManager accounts = mock(UserAccountManager.class);
        when(accounts.hasUsers()).thenReturn(true);

        WebServer server = controlWithAccounts(accounts).startWeb(3013);

        assertNotNull(server);
        assertEquals(3013, server.getPort());
        server.stop();
    }

    @Test
    void runPreparesDatabaseAndStopsWhenWebViewCannotStart() throws Exception {
        FileHandler files = mock(FileHandler.class);
        FacilityManager facilities = mock(FacilityManager.class);
        MissionManager missions = mock(MissionManager.class);
        UserAccountManager accounts = mock(UserAccountManager.class);
        when(files.getAvailableFiles()).thenReturn(List.of());
        when(accounts.hasUsers()).thenReturn(false);

        new ProgramControl(files, mock(BriefManager.class), mock(AgentManager.class), facilities,
                mock(AuditLogManager.class), accounts, missions).run(new String[]{"-web"});

        verify(files).writeFile("mission_database.db", "");
        verify(missions).createTable();
        verify(facilities).importTSV(eq("data/facilities.tsv"), any(), eq("data"), eq("mission_database.db"));
    }

    @Test
    void createMessageWebHandlerUsesTheAgentDatabase(@org.junit.jupiter.api.io.TempDir java.nio.file.Path dir) {
        AgentManager agents = mock(AgentManager.class);
        when(agents.getURL()).thenReturn("jdbc:sqlite:" + dir.resolve("messages.db"));
        ProgramControl control = new ProgramControl(mock(FileHandler.class), mock(BriefManager.class), agents,
                mock(FacilityManager.class), mock(AuditLogManager.class), mock(UserAccountManager.class),
                mock(MissionManager.class));

        assertNotNull(control.createMessageWebHandler());
    }

    @Test
    void defaultConstructorUsesRepositoryData() {
        assertDoesNotThrow(() -> new ProgramControl());
    }
    @Test
    void missingAndMalformedKeysProduceClearStartupErrors() {
        try (var files = mockConstruction(FileHandler.class)) {
            var missing = assertThrows(IllegalStateException.class, ProgramControl::new);
            assertTrue(missing.getMessage().contains("Missing data/key.txt"));
        }
        try (var files = mockConstruction(FileHandler.class, (mock, context) ->
                when(mock.readFile("key.txt")).thenReturn("malformed"))) {
            var invalid = assertThrows(IllegalStateException.class, ProgramControl::new);
            assertTrue(invalid.getMessage().contains("Invalid data/key.txt"));
        }
    }

}
