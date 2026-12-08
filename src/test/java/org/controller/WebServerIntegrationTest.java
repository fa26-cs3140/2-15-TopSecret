package org.controller;

import org.managers.AgentManager;
import org.managers.BriefManager;
import org.managers.FacilityManager;
import org.managers.MissionManager;
import org.managers.AuditLogService;
import org.model.UserAccount;
import org.model.Mission.MissionRuleId;
import org.managers.UserAccountManager;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.model.Brief;
import org.model.Mission;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Clock;
import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

// Starts a real server on a test port so 3002 stays free for the running application.
class WebServerIntegrationTest {

    private static final int TEST_PORT = 3012;

    private UserAccountManager accounts;
    private WebServer server;
    private SessionManager sessions;
    private Clock clock;
    private final HttpClient client = HttpClient.newBuilder()
            .followRedirects(HttpClient.Redirect.NEVER)
            .build();

    @BeforeEach
    void setUp() throws Exception {
        accounts = mock(UserAccountManager.class);
        when(accounts.hasUsers()).thenReturn(true);
        when(accounts.getUser("pat")).thenReturn(new UserAccount("pat", true));
        when(accounts.passwordExists("pat")).thenReturn(true);
        when(accounts.verifyLogin("pat", "Secret1")).thenReturn(true);
        when(accounts.getUser("agent7")).thenReturn(new UserAccount("agent7", false));
        when(accounts.verifyLogin("agent7", "Agent77")).thenReturn(true);

        BriefManager briefs = mock(BriefManager.class);
        when(briefs.getRecords("id", "%")).thenReturn(List.of(
                new Brief(1, "Operation <Sandtrap>", "1970-11-03", "Bug the pouch.", null)));
        MissionManager missions = mock(MissionManager.class);
        when(missions.getRecords("id", "%")).thenReturn(List.of(
                new Mission(4, "Joint Op", new int[]{1}, new int[]{2}, 1, MissionRuleId.MOSCOW, true)));
        AppController controller = new AppController(briefs, mock(AgentManager.class), missions,
                mock(FacilityManager.class), mock(AuditLogService.class));
        clock = mock(Clock.class);
        when(clock.instant()).thenReturn(Instant.EPOCH);
        sessions = new SessionManager(clock);
        server = new WebServer(controller, accounts, sessions, TEST_PORT);
        server.start();
    }

    private static AppController newController() {
        return new AppController(mock(BriefManager.class), mock(AgentManager.class), mock(MissionManager.class),
                mock(FacilityManager.class), mock(AuditLogService.class));
    }

    @AfterEach
    void tearDown() {
        server.stop();
    }

    private HttpResponse<String> get(String path, String cookie) throws Exception {
        HttpRequest.Builder request = HttpRequest.newBuilder(URI.create("http://localhost:" + TEST_PORT + path));
        if (cookie != null) {
            request.header("Cookie", cookie);
        }
        return client.send(request.GET().build(), HttpResponse.BodyHandlers.ofString());
    }

    private HttpResponse<String> login(String username, String password) throws Exception {
        String form = "username=" + username + "&password=" + password;
        HttpRequest request = HttpRequest.newBuilder(URI.create("http://localhost:" + TEST_PORT + "/login"))
                .header("Content-Type", "application/x-www-form-urlencoded")
                .POST(HttpRequest.BodyPublishers.ofString(form))
                .build();
        return client.send(request, HttpResponse.BodyHandlers.ofString());
    }

    private String sessionCookie(HttpResponse<String> response) {
        String header = response.headers().firstValue("Set-Cookie").orElseThrow();
        return header.split(";")[0];
    }

    @Test
    void oneIncompleteLoginBodyDoesNotBlockAnotherVisitor() throws Exception {
        try (var stalled = new java.net.Socket("localhost", TEST_PORT)) {
            stalled.getOutputStream().write(("POST /login HTTP/1.1\r\nHost: localhost:" + TEST_PORT
                    + "\r\nContent-Length: 100\r\nContent-Type: application/x-www-form-urlencoded\r\n\r\nusername=p")
                    .getBytes(java.nio.charset.StandardCharsets.UTF_8));
            stalled.getOutputStream().flush();
            HttpRequest request = HttpRequest.newBuilder(URI.create("http://localhost:" + TEST_PORT + "/"))
                    .timeout(java.time.Duration.ofSeconds(3)).GET().build();
            assertEquals(200, client.send(request, HttpResponse.BodyHandlers.ofString()).statusCode());
        }
    }

    @Test
    void oversizedLoginFormIsRejectedWithoutAuthenticating() throws Exception {
        var request = HttpRequest.newBuilder(URI.create("http://localhost:" + TEST_PORT + "/login"))
                .POST(HttpRequest.BodyPublishers.ofString("username=" + "x".repeat(65_536))).build();
        var response = client.send(request, HttpResponse.BodyHandlers.ofString());
        assertEquals(400, response.statusCode());
        assertTrue(response.headers().firstValue("Set-Cookie").isEmpty());
        verify(accounts, never()).verifyLogin(anyString(), anyString());
    }

    @Test
    void rootShowsLoginForm() throws Exception {
        HttpResponse<String> response = get("/", null);

        assertEquals(200, response.statusCode());
        assertTrue(response.body().contains("<form"));
        assertTrue(response.body().contains("name=\"username\""));
        assertTrue(response.body().contains("type=\"password\""));
    }

    @Test
    void validLoginSetsSessionCookieThatExpiresWithBrowser() throws Exception {
        HttpResponse<String> response = login("pat", "Secret1");

        String header = response.headers().firstValue("Set-Cookie").orElseThrow();
        assertTrue(header.startsWith("session="));
        assertFalse(header.contains("Expires"));
        assertFalse(header.contains("Max-Age"));
    }

    @Test
    void invalidLoginShowsErrorWithoutCookie() throws Exception {
        HttpResponse<String> response = login("pat", "wrong");

        assertTrue(response.body().contains("Incorrect username or password"));
        assertTrue(response.headers().firstValue("Set-Cookie").isEmpty());
    }

    @Test
    void pagesRedirectToLoginWithoutCookie() throws Exception {
        for (String path : new String[]{"/menu", "/briefs", "/agents", "/facilities", "/missions", "/audit"}) {
            HttpResponse<String> response = get(path, null);

            assertEquals(303, response.statusCode(), path);
            assertEquals("/", response.headers().firstValue("Location").orElseThrow(), path);
        }
    }

    @Test
    void pagesLoadWithSessionCookie() throws Exception {
        String cookie = sessionCookie(login("pat", "Secret1"));

        assertEquals(200, get("/menu", cookie).statusCode());
        assertEquals(200, get("/briefs", cookie).statusCode());
    }

    @Test
    void missionsListAndDetailLoadWithSessionCookie() throws Exception {
        String cookie = sessionCookie(login("pat", "Secret1"));

        assertTrue(get("/menu", cookie).body().contains("href=\"/missions\""));
        assertTrue(get("/missions", cookie).body().contains("<a href=\"/missions/4\">4. Joint Op</a>"));
        assertEquals(200, get("/missions/4", cookie).statusCode());
    }

    @Test
    void fakeCookieIsRejected() throws Exception {
        assertEquals(303, get("/menu", "session=made-up").statusCode());
    }

    @Test
    void logoutEndsSession() throws Exception {
        String cookie = sessionCookie(login("pat", "Secret1"));

        get("/logout", cookie);

        assertEquals(303, get("/menu", cookie).statusCode());
    }

    @Test
    void expiredAndRevokedCookiesRedirectOnTheNextRequest() throws Exception {
        String idleCookie = sessionCookie(login("agent7", "Agent77"));
        when(clock.instant()).thenReturn(Instant.EPOCH.plusSeconds(30 * 60));
        assertEquals(303, get("/menu", idleCookie).statusCode());

        String revokedCookie = sessionCookie(login("agent7", "Agent77"));
        String token = SessionManager.tokenFromCookieHeader(revokedCookie);
        sessions.revokeSession(new UserAccount("pat", true), token);

        HttpResponse<String> response = get("/menu", revokedCookie);
        assertEquals(303, response.statusCode());
        assertEquals("/", response.headers().firstValue("Location").orElseThrow());
    }

    @Test
    void requestsKeepTheSessionAliveBeyondItsInitialLifetime() throws Exception {
        String cookie = sessionCookie(login("pat", "Secret1"));
        when(clock.instant()).thenReturn(Instant.EPOCH.plusSeconds(29 * 60));
        assertEquals(200, get("/menu", cookie).statusCode());
        when(clock.instant()).thenReturn(Instant.EPOCH.plusSeconds(58 * 60));
        assertEquals(200, get("/briefs", cookie).statusCode());
        when(clock.instant()).thenReturn(Instant.EPOCH.plusSeconds(88 * 60));
        assertEquals(303, get("/menu", cookie).statusCode());
    }

    @Test
    void serverDoesNotStartWithoutAccounts() {
        when(accounts.hasUsers()).thenReturn(false);
        AppController controller = newController();
        WebServer empty = new WebServer(controller, accounts, new SessionManager(), TEST_PORT + 1);

        assertThrows(IllegalStateException.class, empty::start);
    }

    @Test
    void briefListLinksToRecordPagesAndEscapesHtml() throws Exception {
        String cookie = sessionCookie(login("pat", "Secret1"));

        String body = get("/briefs", cookie).body();

        assertTrue(body.contains("<a href=\"/briefs/1\">1. Operation &lt;Sandtrap&gt;</a>"));
    }

    @Test
    void recordPageShowsDetails() throws Exception {
        String cookie = sessionCookie(login("pat", "Secret1"));

        String body = get("/briefs/1", cookie).body();

        assertTrue(body.contains("<p>Date: 1970-11-03</p>"));
        assertTrue(body.contains("<p>Text: Bug the pouch.</p>"));
    }

    @Test
    void stylesheetIsServedWithoutLoginAndOtherFilesAreNot() throws Exception {
        HttpResponse<String> css = get("/css/style.css", null);
        assertEquals(200, css.statusCode());
        assertTrue(css.headers().firstValue("Content-Type").orElse("").startsWith("text/css"));
        assertFalse(css.body().isBlank());

        assertEquals(404, get("/css/missing.css", null).statusCode());
        assertEquals(404, get("/css/..%2F..%2Fkey.txt", null).statusCode());
    }

    @Test
    void unknownPagesAndBadIdsReturnNotFound() throws Exception {
        String cookie = sessionCookie(login("pat", "Secret1"));

        assertEquals(404, get("/nothing", cookie).statusCode());
        assertEquals(404, get("/briefs/abc", cookie).statusCode());
        assertEquals(404, get("/briefs/1/extra", cookie).statusCode());
    }

    @Test
    void standardUserCannotSeeAuditLog() throws Exception {
        String cookie = sessionCookie(login("agent7", "Agent77"));

        assertFalse(get("/menu", cookie).body().contains("/audit"));
        var audit = get("/audit", cookie);
        assertEquals(403, audit.statusCode());
        assertTrue(audit.body().contains("Access denied"));
    }

    @Test
    void loggedInUserVisitingRootGoesToMenu() throws Exception {
        String cookie = sessionCookie(login("pat", "Secret1"));

        HttpResponse<String> response = get("/", cookie);

        assertEquals(303, response.statusCode());
        assertEquals("/menu", response.headers().firstValue("Location").orElseThrow());
    }
}
