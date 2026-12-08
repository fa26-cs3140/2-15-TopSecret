package org.controller;

import com.sun.net.httpserver.Headers;
import com.sun.net.httpserver.HttpExchange;
import org.junit.jupiter.api.Test;
import org.model.RecordType;
import org.model.UserAccount;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class MissionBriefHandlerTest {
    private final UserAccount admin = new UserAccount("admin", true);

    private HttpExchange exchange(String method, String path, String body) {
        var exchange = mock(HttpExchange.class);
        when(exchange.getRequestURI()).thenReturn(URI.create(path));
        when(exchange.getRequestMethod()).thenReturn(method);
        when(exchange.getResponseHeaders()).thenReturn(new Headers());
        when(exchange.getResponseBody()).thenReturn(new ByteArrayOutputStream());
        when(exchange.getRequestBody()).thenReturn(new ByteArrayInputStream(body.getBytes(StandardCharsets.UTF_8)));
        return exchange;
    }

    @Test
    void pathIsAnExactPositiveMissionIdAndConstructorRequiresDependencies() {
        assertEquals(12, MissionBriefHandler.missionId("/missions/12/briefs/new"));
        for (String invalid : new String[]{null, "/missions/0/briefs/new", "/missions/-1/briefs/new",
                "/missions/999999999999/briefs/new", "/missions/1/briefs/new/extra"}) {
            assertNull(MissionBriefHandler.missionId(invalid));
        }
        assertThrows(NullPointerException.class, () -> new MissionBriefHandler(null));
    }

    @Test
    void formUsesItsMissionPathAndSuccessfulPostRedirectsBackThere() throws Exception {
        var controller = mock(AppController.class);
        when(controller.canEdit(admin)).thenReturn(true);
        when(controller.formValues(RecordType.MISSION, 12)).thenReturn(Map.of("title", "Recon"));
        var handler = new MissionBriefHandler(controller, user -> 2);
        var form = exchange("GET", "/missions/12/briefs/new", "");
        handler.handle(form, admin);
        assertTrue(form.getResponseBody().toString().contains("New messages: 2 unread"));
        assertTrue(form.getResponseBody().toString().contains("action=\"/missions/12/briefs/new\""));
        var post = exchange("POST", "/missions/12/briefs/new", "title=Brief&missionId=99");
        handler.handle(post, admin);
        verify(controller).createMissionBrief(12, Map.of("title", "Brief", "missionId", "99"), admin);
        assertEquals("/missions/12", post.getResponseHeaders().getFirst("Location"));
    }

    @Test
    void invalidInputIsPreservedAndInvalidPathsNeverReachPersistence() throws Exception {
        var controller = mock(AppController.class);
        when(controller.canEdit(admin)).thenReturn(true);
        when(controller.formValues(RecordType.MISSION, 12)).thenReturn(Map.of());
        when(controller.createMissionBrief(eq(12), anyMap(), eq(admin)))
                .thenThrow(new IllegalArgumentException("Invalid date"));
        var handler = new MissionBriefHandler(controller);
        var invalid = exchange("POST", "/missions/12/briefs/new", "title=Keep+this");
        handler.handle(invalid, admin);
        assertTrue(invalid.getResponseBody().toString().contains("Keep this"));
        assertTrue(invalid.getResponseBody().toString().contains("Invalid date"));
        var absent = exchange("GET", "/unknown", "");
        handler.handle(absent, admin);
        verify(absent).sendResponseHeaders(eq(404), anyLong());
        var denied = exchange("GET", "/missions/12/briefs/new", "");
        handler.handle(denied, new UserAccount("other", false));
        verify(denied).sendResponseHeaders(eq(403), anyLong());
    }
}
