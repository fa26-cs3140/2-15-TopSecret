package org.controller;

import com.sun.net.httpserver.HttpExchange;
import org.model.UserAccount;
import org.view.MissionBriefJsonView;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

public final class MissionBriefDownloadHandler {

    private final AppController controller;

    public MissionBriefDownloadHandler(AppController controller) {
        this.controller = java.util.Objects.requireNonNull(controller);
    }

    static Integer missionId(String path) {
        if (path == null || !path.matches("/missions/[1-9][0-9]{0,8}/briefs/download")) {
            return null;
        }

        return Integer.valueOf(path.split("/")[2]);
    }

    public void handle(HttpExchange exchange, UserAccount user) throws IOException {
        Integer id = missionId(exchange.getRequestURI().getPath());

        if (id == null) {
            WebServer.send(exchange, 404, "<p>Page not found.</p>");
            return;
        }

        if (!"GET".equals(exchange.getRequestMethod())) {
            exchange.getResponseHeaders().set("Allow", "GET");
            WebServer.send(exchange, 405, "<p>Unsupported request method.</p>");
            return;
        }

        var briefs = controller.missionBriefsForDownload(id, user);

        if (briefs.isEmpty()) {
            WebServer.send(exchange, 404, "<p>Mission not found.</p>");
            return;
        }

        byte[] bytes = MissionBriefJsonView
                .render(id, briefs.get())
                .getBytes(StandardCharsets.UTF_8);

        var headers = exchange.getResponseHeaders();

        headers.set("Content-Type", "application/json; charset=utf-8");

        headers.set("Content-Disposition", "attachment; filename=\"mission-" + id + "-briefs.json\"");

        headers.set("Cache-Control", "no-store");
        headers.set("X-Content-Type-Options", "nosniff");

        exchange.sendResponseHeaders(200, bytes.length);

        try (var output = exchange.getResponseBody()) {
            output.write(bytes);
        }
    }
}