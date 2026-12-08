package org.controller;

import com.sun.net.httpserver.HttpExchange;
import org.managers.AgentPortraitStore;
import org.model.RecordType;
import org.model.UserAccount;
import org.view.HtmlPage;

import java.io.IOException;
import java.util.Objects;
import java.util.function.ToLongFunction;

/** Authenticated portrait viewing and administrator-only file replacement. */
public final class AgentPortraitHandler {
    private final AppController controller;
    private final AgentPortraitStore portraits;
    private final ToLongFunction<UserAccount> unread;

    public AgentPortraitHandler(AppController controller, AgentPortraitStore portraits,
                                ToLongFunction<UserAccount> unread) {
        this.controller = Objects.requireNonNull(controller);
        this.portraits = Objects.requireNonNull(portraits);
        this.unread = Objects.requireNonNull(unread);
    }

    static Integer agentId(String path) {
        if (path == null || !path.matches("/agents/[1-9][0-9]{0,8}/portrait(?:/edit)?")) {
            return null;
        }
        return Integer.valueOf(path.split("/")[2]);
    }

    public void handle(HttpExchange exchange, UserAccount user) throws IOException {
        Integer id = agentId(exchange.getRequestURI().getPath());
        if (user == null) {
            WebServer.redirect(exchange, "/");
            return;
        }
        if (id == null || controller.formValues(RecordType.AGENT, id) == null) {
            WebServer.send(exchange, 404, "<p>Agent not found.</p>");
            return;
        }
        boolean edit = exchange.getRequestURI().getPath().endsWith("/edit");
        String method = exchange.getRequestMethod();
        if ((edit || method.equals("POST")) && !controller.canEdit(user)) {
            WebServer.send(exchange, 403, "<p>Only administrators can change portraits.</p>");
            return;
        }
        try {
            if (edit && method.equals("GET")) {
                form(exchange, user, id, null, 200);
            } else if (!edit && method.equals("POST")) {
                byte[] image = PortraitUpload.read(exchange.getRequestHeaders().getFirst("Content-Type"),
                        exchange.getRequestBody());
                portraits.save(id, image);
                WebServer.redirect(exchange, "/agents/" + id);
            } else if (!edit && method.equals("GET")) {
                byte[] image = portraits.read(id);
                if (image == null) {
                    WebServer.send(exchange, 404, "<p>No portrait is available.</p>");
                    return;
                }
                exchange.getResponseHeaders().set("Content-Type", "image/png");
                exchange.getResponseHeaders().set("X-Content-Type-Options", "nosniff");
                exchange.getResponseHeaders().set("Cache-Control", "no-store");
                exchange.sendResponseHeaders(200, image.length);
                try (var output = exchange.getResponseBody()) {
                    output.write(image);
                }
            } else {
                WebServer.send(exchange, 405, "<p>Unsupported request method.</p>");
            }
        } catch (IllegalArgumentException invalid) {
            form(exchange, user, id, invalid.getMessage(), 400);
        } catch (IOException unavailable) {
            WebServer.send(exchange, 503, "<p>Portrait storage is temporarily unavailable.</p>");
        }
    }

    private void form(HttpExchange exchange, UserAccount user, int id, String error, int status) throws IOException {
        String body = error == null ? "" : "<p role=\"alert\">" + HtmlPage.escape(error) + "</p>";
        body += "<form method=\"post\" enctype=\"multipart/form-data\" action=\"/agents/" + id + "/portrait\">"
                + "<p><label for=\"portrait\">PNG or JPEG portrait (maximum 2 MiB)</label>"
                + "<input id=\"portrait\" name=\"portrait\" type=\"file\" accept=\"image/png,image/jpeg\" required></p>"
                + "<p><button type=\"submit\">Save portrait</button></p></form>"
                + "<p><a href=\"/agents/" + id + "\">Cancel</a></p>";
        WebServer.send(exchange, status, HtmlPage.page("Agent portrait", body, true, true, unread.applyAsLong(user)));
    }
}
