package org.view;

public final class AuditLogView {
    private AuditLogView() { }

    // Generate the HTML for the audit log filtering feature
    public static String render(String username, boolean descending, String entries) {
        return "<form method=\"get\" action=\"/audit\">\n"

                + "<p><label for=\"user\">Filter by username:</label> "
                + "<input type=\"text\" id=\"user\" name=\"user\" value=\""
                + HtmlPage.escape(username)
                + "\" placeholder=\"All users\"></p>\n"

                + "<p><label for=\"sort\">Sort by date (UTC):</label> "
                + "<select id=\"sort\" name=\"sort\">"

                + "<option value=\"asc\""
                + (descending ? "" : " selected")
                + ">Oldest first</option>"

                + "<option value=\"desc\""
                + (descending ? " selected" : "")
                + ">Newest first</option>"

                + "</select></p>\n"

                + "<button type=\"submit\">Apply</button> "
                + "<a href=\"/audit\">Clear filters</a>\n"

                + "</form>\n"
                + HtmlPage.list(entries, null);
    }
}