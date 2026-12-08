package org.controller;

import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;
import org.managers.*;
import org.model.*;
import org.model.Mission.MissionRuleId;
import org.model.messaging.*;
import org.view.AgencyInterface;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.sql.DriverManager;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/** Real HTTP, SQLite, audit, terminal and recipient-read-state acceptance tests. */
class MissionBriefNotificationsIntegrationTest {
    @TempDir Path directory;
    private final HttpClient client = HttpClient.newHttpClient();
    private String url;
    private WebServer server;
    private AgentManager agents;
    private BriefManager briefs;
    private MissionManager missions;
    private FacilityManager facilities;
    private AuditLogManager audit;
    private SqliteUserAccountStore users;
    private SqliteMessageStore messages;
    private UserAccountManager accounts;
    private int mission;
    private int ghost;
    private String adminCookie;
    private String ghostCookie;
    private String senderCookie;

    @BeforeEach
    void setUp() throws Exception {
        url = "jdbc:sqlite:" + directory.resolve("agency.db");
        facilities = new FacilityManager(url);
        int facility = facilities.addRecord("HQ", "HQ", 1).getId();
        agents = new AgentManager(url);
        briefs = new BriefManager(url);
        missions = new MissionManager(url);
        agents.createTable();
        briefs.createTable();
        missions.createTable();
        ghost = agents.addRecord("Ghost", "1990-01-01", null, null, facility).getId();
        int brief = briefs.addRecord("Original", "2020-01-01", "Text").getId();
        mission = missions.addRecord("Recon", new int[]{brief}, new int[]{ghost}, facility, MissionRuleId.MOSCOW, true).getId();
        users = new SqliteUserAccountStore(url);
        accounts = mock(UserAccountManager.class);
        when(accounts.hasUsers()).thenReturn(true);
        for (String name : List.of("admin", "ghost", "sender")) {
            var user = new UserAccount(name, name.equals("admin"));
            users.addUser(user);
            when(accounts.getUser(name)).thenReturn(user);
            when(accounts.verifyLogin(name, "Secret1")).thenReturn(true);
        }
        audit = new AuditLogManager(url);
        startServer();
        adminCookie = login("admin");
        ghostCookie = login("ghost");
        senderCookie = login("sender");
    }

    private void startServer() throws Exception {
        messages = new SqliteMessageStore(url);
        server = new WebServer(new AppController(briefs, agents, missions, facilities, audit), accounts,
                new SessionManager(accounts), 0, new MessageWebHandler(agents, users, messages));
        server.start();
    }

    @AfterEach
    void stop() {
        if (server != null) server.stop();
    }

    private HttpResponse<String> request(String method, String path, String cookie, Map<String, String> form)
            throws Exception {
        var builder = HttpRequest.newBuilder(URI.create("http://localhost:" + server.getPort() + path))
                .timeout(java.time.Duration.ofSeconds(10));
        if (cookie != null) builder.header("Cookie", cookie);
        String body = form.entrySet().stream().map(entry -> URLEncoder.encode(entry.getKey(), StandardCharsets.UTF_8)
                + "=" + URLEncoder.encode(entry.getValue(), StandardCharsets.UTF_8))
                .collect(java.util.stream.Collectors.joining("&"));
        if (method.equals("POST")) builder.header("Content-Type", "application/x-www-form-urlencoded");
        return client.send(builder.method(method, method.equals("POST") ? HttpRequest.BodyPublishers.ofString(body)
                : HttpRequest.BodyPublishers.noBody()).build(), HttpResponse.BodyHandlers.ofString());
    }

    private HttpResponse<String> get(String path, String cookie) throws Exception {
        return request("GET", path, cookie, Map.of());
    }

    private String login(String username) throws Exception {
        var response = request("POST", "/login", null, Map.of("username", username, "password", "Secret1"));
        assertEquals(303, response.statusCode());
        return response.headers().firstValue("Set-Cookie").orElseThrow().split(";")[0];
    }

    private String formPath() {
        return "/missions/" + mission + "/briefs/new";
    }

    @Test
    void missionFormLinksNewBriefToItsPathWithoutReplacingAnyAssignments() throws Exception {
        assertTrue(get("/missions/" + mission, adminCookie).body().contains("href=\"" + formPath() + "\""));
        var form = get(formPath(), adminCookie);
        assertEquals(200, form.statusCode());
        assertTrue(form.body().contains("action=\"" + formPath() + "\""));
        assertTrue(form.body().contains("Cancel"));
        assertFalse(form.body().contains("<script"));
        var saved = request("POST", formPath(), adminCookie, Map.of("title", "O'Brien <West>",
                "date", "2026-12-04", "text", "  First\nSecond  ", "missionId", "99999"));
        assertEquals(303, saved.statusCode());
        assertEquals("/missions/" + mission, saved.headers().firstValue("Location").orElseThrow());
        var persisted = missions.getRecords("id", String.valueOf(mission)).getFirst();
        assertArrayEquals(new int[]{1, 2}, persisted.getBriefIds());
        assertArrayEquals(new int[]{ghost}, persisted.getAgentIds());
        assertEquals("  First\nSecond  ", briefs.getRecords("id", "2").getFirst().getText());
        assertTrue(get("/missions/" + mission, adminCookie).body().contains("O&#39;Brien &lt;West&gt;"));
        var writes = audit.getAuditLog().stream().filter(e -> !e.getAction().equals("READ")).toList();
        assertEquals(2, writes.size());
        assertEquals(List.of("BRIEF", "MISSION"), writes.stream().map(AuditLogEntry::getContentType).toList());
        assertTrue(writes.stream().allMatch(e -> e.getUsername().equals("admin") && e.getTimestamp() != null));
    }

    @Test
    void invalidFormsPermissionsMissingMissionsAndUnsupportedMethodsDoNotWrite() throws Exception {
        assertEquals(303, get(formPath(), null).statusCode());
        assertEquals(403, get(formPath(), ghostCookie).statusCode());
        assertEquals(403, request("POST", formPath(), ghostCookie, Map.of("is_admin", "true")).statusCode());
        assertEquals(404, get("/missions/99999/briefs/new", adminCookie).statusCode());
        assertEquals(404, get("/missions/0/briefs/new", adminCookie).statusCode());
        assertEquals(405, request("DELETE", formPath(), adminCookie, Map.of()).statusCode());
        var invalid = request("POST", formPath(), adminCookie,
                Map.of("title", "Keep <this>", "date", "2026-02-30", "text", "Body"));
        assertEquals(200, invalid.statusCode());
        assertTrue(invalid.body().contains("Keep &lt;this&gt;"));
        assertTrue(invalid.body().contains("role=\"alert\""));
        assertEquals(1, briefs.getRecords("id", "%").size());
        assertTrue(audit.getAuditLog().isEmpty());
    }

    @Test
    void rejectedMissionAuditRollsBackBriefAndLinkAndEarlierCreateAudit() throws Exception {
        try (var c = DriverManager.getConnection(url); var s = c.createStatement()) {
            s.execute("CREATE TRIGGER reject_mission_audit BEFORE INSERT ON audit_log "
                    + "WHEN NEW.content_type='MISSION' AND NEW.action='UPDATE' "
                    + "BEGIN SELECT RAISE(ABORT, 'forced failure'); END");
        }
        var result = request("POST", formPath(), adminCookie,
                Map.of("title", "No orphan", "date", "2026-12-04", "text", "Body"));
        assertEquals(200, result.statusCode());
        assertTrue(result.body().contains("Unable to save"));
        assertEquals(1, briefs.getRecords("id", "%").size());
        assertArrayEquals(new int[]{1}, missions.getRecords("id", "%").getFirst().getBriefIds());
        assertTrue(audit.getAuditLog().isEmpty());
    }

    @Test
    void deliveryAfterLoginShowsOnlyForRecipientAndReadingClearsTheIndicator() throws Exception {
        assertFalse(get("/menu", ghostCookie).body().contains("New messages:"));
        var delivered = request("POST", "/messages", senderCookie,
                Map.of("recipientAgentId", String.valueOf(ghost), "body", "Secret", "username", "admin"));
        assertEquals(303, delivered.statusCode());
        for (String path : List.of("/menu", "/briefs", "/missions/" + mission, "/messages", "/messages/new")) {
            assertTrue(get(path, ghostCookie).body().contains("New messages: 1 unread"), path);
            assertFalse(get(path, senderCookie).body().contains("New messages:"), path);
        }
        assertFalse(get("/menu?username=ghost", adminCookie).body().contains("New messages:"));
        assertFalse(messages.findForRecipient("ghost").getFirst().isRead());
        long id = messages.findForRecipient("ghost").getFirst().getId();
        assertEquals(404, get("/messages/" + id, senderCookie).statusCode());
        assertTrue(get("/menu", ghostCookie).body().contains("New messages: 1 unread"));
        assertFalse(get("/messages/" + id, ghostCookie).body().contains("New messages:"));
        assertTrue(messages.findForRecipient("ghost").getFirst().isRead());
        assertFalse(get("/menu", ghostCookie).body().contains("New messages:"));
    }

    @Test
    void unreadStateSurvivesRestartAndAppearsOnTheNextTerminalMenu() throws Exception {
        request("POST", "/messages", senderCookie,
                Map.of("recipientAgentId", String.valueOf(ghost), "body", "Arrived while logged in"));
        server.stop();
        startServer();
        ghostCookie = login("ghost");
        assertTrue(get("/menu", ghostCookie).body().contains("New messages: 1 unread"));
        var out = new ByteArrayOutputStream();
        var user = accounts.getUser("ghost");
        var terminal = new AgencyInterface(agents, facilities, briefs, accounts, missions, audit, user,
                new Scanner("0\n"), new PrintStream(out));
        terminal.enableMessaging(new AuthenticatedMessageService(agents, users, messages, user));
        terminal.displayMainMenu();
        assertTrue(out.toString().contains("New messages: 1 unread"));
        messages.markAsRead(messages.findForRecipient("ghost").getFirst().getId(), "ghost");
        out.reset();
        terminal.displayMainMenu();
        assertFalse(out.toString().contains("New messages:"));
    }

    @Test
    void terminalMissionViewCreatesTheBriefUsingTheSameAtomicBoundary() {
        var out = new ByteArrayOutputStream();
        var terminal = new AgencyInterface(agents, facilities, briefs, accounts, missions, audit,
                accounts.getUser("admin"), new Scanner("4\n2\n" + mission
                + "\n1\nTerminal brief\n2026-12-04\nBody\n0\n0\n"), new PrintStream(out));
        terminal.run();
        assertTrue(out.toString().contains("Added brief 2 to mission " + mission));
        assertArrayEquals(new int[]{1, 2}, missions.getRecords("id", "%").getFirst().getBriefIds());
    }

    @Test
    void concurrentAppendRequestsKeepEveryBriefWithoutLosingAgents() throws Exception {
        try (var pool = java.util.concurrent.Executors.newFixedThreadPool(4)) {
            var tasks = new ArrayList<java.util.concurrent.Future<Integer>>();
            for (int index = 0; index < 12; index++) {
                int number = index;
                tasks.add(pool.submit(() -> request("POST", formPath(), adminCookie,
                        Map.of("title", "Concurrent " + number, "date", "2026-12-04", "text", "Body")).statusCode()));
            }
            for (var task : tasks) assertEquals(303, task.get());
        }
        var saved = missions.getRecords("id", "%").getFirst();
        assertEquals(13, saved.getBriefIds().length);
        assertEquals(13, Arrays.stream(saved.getBriefIds()).distinct().count());
        assertArrayEquals(new int[]{ghost}, saved.getAgentIds());
        assertEquals(24, audit.getAuditLog().size());
    }
}
