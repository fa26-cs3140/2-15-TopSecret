package org.controller;

import com.sun.net.httpserver.Headers;
import com.sun.net.httpserver.HttpExchange;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.model.Brief;
import org.model.UserAccount;

import java.io.ByteArrayOutputStream;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class MissionBriefDownloadHandlerTest {

    private AppController controller;
    private MissionBriefDownloadHandler handler;
    private HttpExchange exchange;
    private UserAccount user;

    private Headers headers;
    private ByteArrayOutputStream output;

    @BeforeEach
    void setup() {
        controller = mock(AppController.class);
        exchange = mock(HttpExchange.class);
        user = mock(UserAccount.class);

        handler = new MissionBriefDownloadHandler(controller);

        headers = new Headers();
        output = new ByteArrayOutputStream();

        when(exchange.getResponseHeaders()).thenReturn(headers);
        when(exchange.getResponseBody()).thenReturn(output);
    }

    private void prepareRequest(String method, String path) {
        when(exchange.getRequestMethod()).thenReturn(method);
        when(exchange.getRequestURI()).thenReturn(URI.create(path));
    }

    @Test
    void constructorRejectsNullController() {
        assertThrows(NullPointerException.class, () -> new MissionBriefDownloadHandler(null));
    }

    @Test
    void extractsValidMissionId() {
        assertEquals(7, MissionBriefDownloadHandler.missionId("/missions/7/briefs/download"));
    }

    @Test
    void rejectsInvalidMissionPaths() {
        assertNull(MissionBriefDownloadHandler.missionId(null));

        assertNull(MissionBriefDownloadHandler.missionId(
                "/missions"
        ));

        assertNull(MissionBriefDownloadHandler.missionId(
                "/missions/abc/briefs/download"
        ));

        assertNull(MissionBriefDownloadHandler.missionId(
                "/missions/-1/briefs/download"
        ));

        assertNull(MissionBriefDownloadHandler.missionId(
                "/missions/0/briefs/download"
        ));

        assertNull(MissionBriefDownloadHandler.missionId(
                "/missions/9999999999/briefs/download"
        ));
    }

    @Test
    void returns404ForInvalidPath() throws Exception {
        prepareRequest("GET", "/missions/abc/briefs/download");

        handler.handle(exchange, user);

        verify(exchange).sendResponseHeaders(eq(404), anyLong());
        verifyNoInteractions(controller);
    }

    @Test
    void returns405ForUnsupportedHttpMethod() throws Exception {
        prepareRequest("POST", "/missions/7/briefs/download");

        handler.handle(exchange, user);

        verify(exchange).sendResponseHeaders(eq(405), anyLong());

        assertEquals("GET", headers.getFirst("Allow"));

        verifyNoInteractions(controller);
    }

    @Test
    void returns404ForMissingMission() throws Exception {
        prepareRequest("GET", "/missions/7/briefs/download");

        when(controller.missionBriefsForDownload(7, user)).thenReturn(Optional.empty());

        handler.handle(exchange, user);

        verify(exchange).sendResponseHeaders(eq(404), anyLong());
    }

    @Test
    void downloadsEmptyJsonArray() throws Exception {
        prepareRequest("GET", "/missions/7/briefs/download");

        when(controller.missionBriefsForDownload(7, user)).thenReturn(Optional.of(List.of()));

        handler.handle(exchange, user);

        verify(exchange).sendResponseHeaders(200, 2L);

        assertEquals("[]", output.toString(StandardCharsets.UTF_8));
    }

    @Test
    void downloadsBriefsWithCorrectHeaders() throws Exception {
        prepareRequest("GET", "/missions/7/briefs/download");

        Brief brief = new Brief(1, "Recon", "2026-12-05", "Details", null);

        when(controller.missionBriefsForDownload(7, user)).thenReturn(Optional.of(List.of(brief)));

        handler.handle(exchange, user);

        String expected =
                "[{\"id\":1,\"title\":\"Recon\","
                        + "\"date\":\"2026-12-05\","
                        + "\"text\":\"Details\",\"missionId\":7}]";

        assertEquals(
                expected,
                output.toString(StandardCharsets.UTF_8)
        );

        assertEquals(
                "application/json; charset=utf-8",
                headers.getFirst("Content-Type")
        );

        assertEquals(
                "attachment; filename=\"mission-7-briefs.json\"",
                headers.getFirst("Content-Disposition")
        );

        assertEquals(
                "no-store",
                headers.getFirst("Cache-Control")
        );

        assertEquals(
                "nosniff",
                headers.getFirst("X-Content-Type-Options")
        );

        verify(exchange).sendResponseHeaders(
                200,
                (long) expected.getBytes(StandardCharsets.UTF_8).length
        );

        verify(controller).missionBriefsForDownload(7, user);
    }
}