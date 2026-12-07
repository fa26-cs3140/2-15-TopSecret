package org.controller;

import com.sun.net.httpserver.HttpExchange;
import org.model.RecordType;
import org.model.UserAccount;
import org.view.FormView;
import org.view.HtmlPage;

import java.io.IOException;
import java.util.Map;
import java.util.Objects;

/** The mission-scoped brief form; the path is the authority for its mission ID. */
public final class MissionBriefHandler {
    private final AppController controller;
    private final java.util.function.ToLongFunction<UserAccount> unread;

    public MissionBriefHandler(AppController controller) {
        this(controller, user -> 0);
    }

    MissionBriefHandler(AppController controller, java.util.function.ToLongFunction<UserAccount> unread) {
        this.unread = java.util.Objects.requireNonNull(unread);
        this.controller = Objects.requireNonNull(controller);
    }

    static Integer missionId(String path) {
        if (path == null || !path.matches("/missions/[1-9][0-9]{0,8}/briefs/new")) {
            return null;
        }
        return Integer.valueOf(path.split("/")[2]);
    }

    public void handle(HttpExchange exchange, UserAccount user) throws IOException {
        Integer mission = missionId(exchange.getRequestURI().getPath());
        if (mission == null) {
            WebServer.send(exchange, 404, "<p>Page not found.</p>");
            return;
        }
        if (!controller.canEdit(user)) {
            WebServer.send(exchange, 403, "<p>Only administrators can add mission briefs.</p>");
            return;
        }
        if (controller.formValues(RecordType.MISSION, mission) == null) {
            WebServer.send(exchange, 404, "<p>Mission not found.</p>");
            return;
        }
        Map<String, String> values = Map.of();
        String error = null;
        if ("POST".equalsIgnoreCase(exchange.getRequestMethod())) {
            values = WebServer.readForm(exchange);
            try {
                controller.createMissionBrief(mission, values, user);
                WebServer.redirect(exchange, "/missions/" + mission);
                return;
            } catch (IllegalArgumentException invalid) {
                error = invalid.getMessage();
            }
        } else if (!"GET".equalsIgnoreCase(exchange.getRequestMethod())) {
            WebServer.send(exchange, 405, "<p>Unsupported request method.</p>");
            return;
        }
        String path = "/missions/" + mission;
        String body = "<p>New brief for mission " + mission + ".</p>"
                + FormView.form(path + "/briefs/new", RecordForms.fieldsFor(RecordType.BRIEF), values, error)
                + "<p><a href=\"" + path + "\">Cancel</a></p>";
        WebServer.send(exchange, 200, HtmlPage.page("Add mission brief", body, true, true, unread.applyAsLong(user)));
    }
}
