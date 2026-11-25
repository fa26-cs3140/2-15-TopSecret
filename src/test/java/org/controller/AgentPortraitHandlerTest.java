package org.controller;

import com.sun.net.httpserver.Headers;
import com.sun.net.httpserver.HttpExchange;
import org.junit.jupiter.api.Test;
import org.managers.AgentPortraitStore;
import org.model.RecordType;
import org.model.UserAccount;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.net.URI;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@org.junit.jupiter.api.Disabled("Acceptance contract pending implementation")
class AgentPortraitHandlerTest {
    @Test
    void validatesConstructorsAndExactRoutes() {
        var controller = mock(AppController.class);
        var store = mock(AgentPortraitStore.class);
        assertThrows(NullPointerException.class, () -> new AgentPortraitHandler(null, store, user -> 0));
        assertThrows(NullPointerException.class, () -> new AgentPortraitHandler(controller, null, user -> 0));
        assertThrows(NullPointerException.class, () -> new AgentPortraitHandler(controller, store, null));
        assertEquals(12, AgentPortraitHandler.agentId("/agents/12/portrait/edit"));
        assertEquals(1, AgentPortraitHandler.agentId("/agents/1/portrait"));
        for (String path : new String[]{"/agents/0/portrait", "/agents/-1/portrait", "/agents/01/portrait", "/agents/1/portrait/no", "", null}) {
            assertNull(AgentPortraitHandler.agentId(path));
        }
    }

    @Test
    void permissionsMethodsRenderingAndStorageFailuresAreHandled() throws Exception {
        for (String scenario : new String[]{"anonymous", "missing", "bad-path", "forbidden", "form", "empty",
                "image", "save", "invalid", "unavailable", "method"}) {
            var controller = mock(AppController.class);
            var store = mock(AgentPortraitStore.class);
            var exchange = mock(HttpExchange.class);
            var output = new ByteArrayOutputStream();
            var response = new Headers();
            when(exchange.getResponseHeaders()).thenReturn(response);
            when(exchange.getResponseBody()).thenReturn(output);
            String path = scenario.equals("bad-path") ? "/bad" : "/agents/1/portrait";
            if (scenario.equals("form") || scenario.equals("forbidden")) path += "/edit";
            when(exchange.getRequestURI()).thenReturn(URI.create(path));
            String method = switch (scenario) {
                case "save", "invalid", "unavailable" -> "POST";
                case "method" -> "DELETE";
                default -> "GET";
            };
            when(exchange.getRequestMethod()).thenReturn(method);
            when(controller.formValues(RecordType.AGENT, 1)).thenReturn(scenario.equals("missing") ? null : Map.of("name", "Ghost"));
            when(controller.canEdit(any())).thenReturn(!scenario.equals("forbidden"));
            var request = new Headers();
            request.set("Content-Type", "multipart/form-data; boundary=test-boundary");
            when(exchange.getRequestHeaders()).thenReturn(request);
            when(exchange.getRequestBody()).thenReturn(new ByteArrayInputStream(
                    PortraitUploadTest.multipart(new byte[]{1, 2}, "x.png")));
            if (scenario.equals("image")) when(store.read(1)).thenReturn(new byte[]{1, 2});
            if (scenario.equals("invalid")) doThrow(new IllegalArgumentException("Bad image")).when(store).save(eq(1), any());
            if (scenario.equals("unavailable")) doThrow(new IOException("Disk failed")).when(store).save(eq(1), any());
            var handler = new AgentPortraitHandler(controller, store, user -> 2);
            handler.handle(exchange, scenario.equals("anonymous") ? null : new UserAccount("admin", true));
            int status = switch (scenario) {
                case "anonymous", "save" -> 303;
                case "missing", "bad-path", "empty" -> 404;
                case "forbidden" -> 403;
                case "invalid" -> 400;
                case "unavailable" -> 503;
                case "method" -> 405;
                default -> 200;
            };
            verify(exchange).sendResponseHeaders(eq(status), anyLong());
            if (scenario.equals("form")) {
                assertTrue(output.toString().contains("multipart/form-data"));
                assertTrue(output.toString().contains("New messages: 2 unread"));
            }
            if (scenario.equals("image")) assertEquals("image/png", response.getFirst("Content-Type"));
        }
    }
}
