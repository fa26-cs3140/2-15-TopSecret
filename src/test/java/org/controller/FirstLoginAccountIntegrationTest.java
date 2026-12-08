package org.controller;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.managers.*;
import org.model.*;
import org.view.AgencyInterface;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.DriverManager;
import java.util.HexFormat;
import java.util.Scanner;

import static org.junit.jupiter.api.Assertions.*;

class FirstLoginAccountIntegrationTest {
    @TempDir Path directory;

    @Test
    void administratorProvisionsOnlyUsernameAndOwnerInitializesPasswordThroughTerminal() throws Exception {
        String url = "jdbc:sqlite:" + directory.resolve("agency.db");
        String alphabet = "abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789:";
        var cipher = new Cipher(new CipherKey(alphabet + "\n" + alphabet.substring(1) + alphabet.charAt(0)));
        var files = new FileHandler(directory.toString());
        var accounts = new UserAccountManager(url, files, cipher);
        var admin = accounts.createFirstUser("Admin", "AdminSecret1");
        var facilities = new FacilityManager(url);
        facilities.createTable();
        var agents = new AgentManager(url);
        agents.createTable();
        var briefs = new BriefManager(url);
        briefs.createTable();
        var missions = new MissionManager(url);
        missions.createTable();
        var audit = new AuditLogManager(url);
        var output = new ByteArrayOutputStream();
        new AgencyInterface(agents, facilities, briefs, accounts, missions, audit, admin,
                new Scanner("5\nGhost\n0\n"), new PrintStream(output)).run();
        assertNotNull(accounts.getUser("Ghost"));
        assertFalse(accounts.getUser("Ghost").isAdmin());
        assertFalse(accounts.passwordExists("Ghost"));
        assertFalse(output.toString().contains("Password:"));
        assertEquals(1, audit.getAuditLog().stream().filter(e -> e.getAction().equals("CREATE")
                && e.getContentType().equals("USER") && e.getContentIdentifier().equals("Ghost")).count());
        assertThrows(IllegalArgumentException.class, () -> accounts.createUser("ghost", false));

        var controller = new AppController(briefs, agents, missions, facilities, audit);
        var server = new WebServer(controller, accounts, new SessionManager(accounts), 0, null,
                new AgentPortraitStore(directory.resolve("portraits")));
        var client = HttpClient.newHttpClient();
        server.start();
        try {
            String base = "http://localhost:" + server.getPort();
            var login = URI.create(base + "/login");
            var form = client.send(HttpRequest.newBuilder(login).GET().build(), HttpResponse.BodyHandlers.ofString());
            assertTrue(form.body().contains("first terminal login"));
            var denied = post(client, login, "username=Ghost&password=OwnerSecret2&newPassword=Attacker1&admin=true");
            assertEquals(200, denied.statusCode());
            assertTrue(denied.headers().firstValue("Set-Cookie").isEmpty());
            assertFalse(accounts.passwordExists("Ghost"));

            var control = new ProgramControl(files, briefs, agents, facilities, audit, accounts, missions);
            var terminal = new AgencyInterface(agents, facilities, briefs, accounts, missions, audit,
                    new UserAccount("__DUMMY__", false), new Scanner("Ghost\nweak\nOwnerSecret2\n"), new PrintStream(output));
            assertTrue(control.authenticate(terminal));
            assertEquals("Ghost", terminal.getCurrentUser().getUsername());
            assertTrue(output.toString().contains("First login"));
            assertTrue(output.toString().contains("Passwords need"));
            assertTrue(accounts.verifyLogin("Ghost", "OwnerSecret2"));
            assertFalse(accounts.verifyLogin("Ghost", "AdminSecret1"));
            assertTrue(accounts.verifyLogin("Admin", "AdminSecret1"));
            assertEquals(303, post(client, login, "username=Ghost&password=OwnerSecret2").statusCode());

            var reopened = new UserAccountManager(url, new FileHandler(directory.toString()), cipher);
            assertFalse(reopened.setInitialPassword("Ghost", "Replacement3"));
            assertTrue(reopened.verifyLogin("Ghost", "OwnerSecret2"));
            assertTrue(reopened.verifyLogin("Admin", "AdminSecret1"));
            var change = new AgencyInterface(agents, facilities, briefs, reopened, missions, audit,
                    reopened.getUser("Ghost"), new Scanner("OwnerSecret2\nReplacement3\n"), new PrintStream(output));
            assertTrue(change.changePasswordMenu());
            assertFalse(reopened.verifyLogin("Ghost", "OwnerSecret2"));
            assertTrue(reopened.verifyLogin("Ghost", "Replacement3"));
            assertTrue(reopened.verifyLogin("Admin", "AdminSecret1"));

            var path = directory.resolve("credentials-" + HexFormat.of().formatHex("Ghost".getBytes(java.nio.charset.StandardCharsets.UTF_8)) + ".cip");
            assertFalse(Files.readString(path).contains("Replacement3"));
            try (var c = DriverManager.getConnection(url); var s = c.createStatement();
                 var columns = s.executeQuery("PRAGMA table_info(users)")) {
                var names = new java.util.ArrayList<String>();
                while (columns.next()) names.add(columns.getString("name"));
                assertEquals(java.util.List.of("username", "is_admin"), names);
            }
            String database = new String(Files.readAllBytes(directory.resolve("agency.db")), java.nio.charset.StandardCharsets.ISO_8859_1);
            for (String secret : java.util.List.of("AdminSecret1", "OwnerSecret2", "Replacement3", "PWD:")) {
                assertFalse(database.contains(secret));
            }
        } finally {
            server.stop();
        }
    }

    private HttpResponse<String> post(HttpClient client, URI uri, String body) throws Exception {
        return client.send(HttpRequest.newBuilder(uri).header("Content-Type", "application/x-www-form-urlencoded")
                .POST(HttpRequest.BodyPublishers.ofString(body)).build(), HttpResponse.BodyHandlers.ofString());
    }
}
