package org.controller;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.managers.*;
import org.model.UserAccount;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Map;
import java.util.concurrent.Executors;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/** Real HTTP, sessions, SQLite agent identity and disk portrait integration. */
@org.junit.jupiter.api.Disabled("Acceptance contract pending implementation")
class AgentPortraitIntegrationTest {
    @TempDir Path directory;
    private final HttpClient client = HttpClient.newHttpClient();
    private WebServer server;
    private AppController controller;
    private UserAccountManager accounts;
    private AgentPortraitStore portraits;
    private String admin;
    private String viewer;
    private int agent;
    private String url;

    @BeforeEach
    void setUp() throws Exception {
        url = "jdbc:sqlite:" + directory.resolve("agency.db");
        var facilities = new FacilityManager(url);
        facilities.createTable();
        int facility = facilities.addRecord("Headquarters", "HQ", 1).getId();
        var agents = new AgentManager(url);
        agents.createTable();
        agent = agents.addRecord("Portrait Agent", "1990-01-01", null, null, facility).getId();
        var briefs = new BriefManager(url);
        briefs.createTable();
        var missions = new MissionManager(url);
        missions.createTable();
        var audit = new AuditLogManager(url);
        var users = new SqliteUserAccountStore(url);
        accounts = mock(UserAccountManager.class);
        when(accounts.hasUsers()).thenReturn(true);
        for (String name : new String[]{"admin", "viewer"}) {
            var user = new UserAccount(name, name.equals("admin"));
            users.addUser(user);
            when(accounts.getUser(name)).thenReturn(user);
            when(accounts.verifyLogin(name, "Secret1")).thenReturn(true);
        }
        controller = new AppController(briefs, agents, missions, facilities, audit);
        portraits = new AgentPortraitStore(directory.resolve("portraits"));
        start();
        admin = login("admin");
        viewer = login("viewer");
    }

    private void start() throws Exception {
        server = new WebServer(controller, accounts, new SessionManager(accounts), 0, null, portraits);
        server.start();
    }

    @AfterEach
    void stop() {
        if (server != null) server.stop();
    }

    private HttpResponse<byte[]> request(String method, String path, String cookie, byte[] bytes, String type)
            throws Exception {
        var builder = HttpRequest.newBuilder(URI.create("http://localhost:" + server.getPort() + path))
                .timeout(java.time.Duration.ofSeconds(15));
        if (cookie != null) builder.header("Cookie", cookie);
        if (type != null) builder.header("Content-Type", type);
        return client.send(builder.method(method, HttpRequest.BodyPublishers.ofByteArray(bytes)).build(),
                HttpResponse.BodyHandlers.ofByteArray());
    }

    private String login(String name) throws Exception {
        var response = request("POST", "/login", null, ("username=" + name + "&password=Secret1").getBytes(),
                "application/x-www-form-urlencoded");
        assertEquals(303, response.statusCode());
        return response.headers().firstValue("Set-Cookie").orElseThrow().split(";")[0];
    }

    private byte[] image(int width, int height) throws Exception {
        var out = new ByteArrayOutputStream();
        ImageIO.write(new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB), "png", out);
        return out.toByteArray();
    }

    private String path() {
        return "/agents/" + agent + "/portrait";
    }

    private HttpResponse<byte[]> upload(int id, byte[] image, String cookie) throws Exception {
        return request("POST", "/agents/" + id + "/portrait", cookie,
                PortraitUploadTest.multipart(image, "../../key.txt"), "multipart/form-data; boundary=test-boundary");
    }

    @Test
    void uploadDisplayReplacementAndRestartUseDiskWithoutChangingTheSchema() throws Exception {
        var form = request("GET", path() + "/edit", admin, new byte[0], null);
        assertEquals(200, form.statusCode());
        assertTrue(new String(form.body()).contains("type=\"file\""));
        assertFalse(new String(form.body()).contains("<script"));
        assertEquals(303, upload(agent, image(3, 4), admin).statusCode());
        var detail = request("GET", "/agents/" + agent, viewer, new byte[0], null);
        assertEquals(200, detail.statusCode());
        assertTrue(new String(detail.body()).contains("src=\"" + path() + "\""));
        assertFalse(new String(detail.body()).contains("Upload or replace"));
        var displayed = request("GET", path(), viewer, new byte[0], null);
        assertEquals("image/png", displayed.headers().firstValue("Content-Type").orElseThrow());
        assertEquals("nosniff", displayed.headers().firstValue("X-Content-Type-Options").orElseThrow());
        assertEquals(4, ImageIO.read(new java.io.ByteArrayInputStream(displayed.body())).getHeight());
        assertTrue(Files.exists(directory.resolve("portraits/" + agent + ".png")));
        assertFalse(Files.exists(directory.resolve("key.txt")));
        byte[] before = displayed.body();
        assertEquals(400, upload(agent, "<svg onload=evil()>".getBytes(), admin).statusCode());
        assertArrayEquals(before, portraits.read(agent));
        assertEquals(303, upload(agent, image(5, 6), admin).statusCode());
        server.stop();
        start();
        viewer = login("viewer");
        assertEquals(6, ImageIO.read(new java.io.ByteArrayInputStream(
                request("GET", path(), viewer, new byte[0], null).body())).getHeight());
        try (var c = java.sql.DriverManager.getConnection(url); var s = c.createStatement();
             var rows = s.executeQuery("PRAGMA table_info(agents)")) {
            while (rows.next()) assertFalse(rows.getString("name").toLowerCase().contains("portrait"));
        }
    }

    @Test
    void rejectsUnauthorizedMalformedMissingAndOversizedUploadsWithoutWriting() throws Exception {
        assertEquals(303, upload(agent, image(1, 1), null).statusCode());
        assertEquals(403, upload(agent, image(1, 1), viewer).statusCode());
        assertEquals(403, request("GET", path() + "/edit", viewer, new byte[0], null).statusCode());
        assertEquals(404, upload(99999, image(1, 1), admin).statusCode());
        assertEquals(404, request("GET", path(), viewer, new byte[0], null).statusCode());
        assertEquals(405, request("DELETE", path(), admin, new byte[0], null).statusCode());
        assertEquals(400, request("POST", path(), admin, new byte[0], "text/plain").statusCode());
        assertEquals(400, upload(agent, new byte[2_200_000], admin).statusCode());
        assertEquals(400, upload(agent, image(4097, 1), admin).statusCode());
        assertFalse(portraits.exists(agent));
        assertFalse(Files.exists(directory.resolve("portraits")));
    }

    @Test
    void concurrentReplacementAlwaysLeavesOneCompleteImageAndNoTemporaryFiles() throws Exception {
        var results = new ArrayList<java.util.concurrent.Future<Integer>>();
        try (var workers = Executors.newFixedThreadPool(8)) {
            for (int i = 0; i < 32; i++) {
                byte[] bytes = image(10 + i, 2);
                results.add(workers.submit(() -> upload(agent, bytes, admin).statusCode()));
            }
            for (var result : results) assertEquals(303, result.get());
        }
        var saved = ImageIO.read(new java.io.ByteArrayInputStream(portraits.read(agent)));
        assertEquals(2, saved.getHeight());
        assertTrue(saved.getWidth() >= 10 && saved.getWidth() < 42);
        try (var files = Files.list(directory.resolve("portraits"))) {
            assertEquals(1, files.count());
        }
    }
}
