package org.view;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class AuditLogViewTest {

    @Test
    void rendersFilterForm() {
        String html = AuditLogView.render("", false, "Example audit entry");

        assertTrue(html.contains("<form method=\"get\" action=\"/audit\">"));
        assertTrue(html.contains("name=\"user\""));
        assertTrue(html.contains("name=\"sort\""));
        assertTrue(html.contains("Apply"));
        assertTrue(html.contains("Clear filters"));
        assertTrue(html.contains("Example audit entry"));
    }

    @Test
    void preservesSelectedUsername() {
        String html = AuditLogView.render("admin", false, "Example audit entry");

        assertTrue(html.contains("value=\"admin\""));
    }

    @Test
    void selectsAscendingOrder() {
        String html = AuditLogView.render("", false, "");

        assertTrue(html.contains("value=\"asc\" selected"));
        assertFalse(html.contains("value=\"desc\" selected"));
    }

    @Test
    void selectsDescendingOrder() {
        String html = AuditLogView.render("", true, "");

        assertTrue(html.contains("value=\"desc\" selected"));
        assertFalse(html.contains("value=\"asc\" selected"));
    }

    @Test
    void escapesUsernameContainingHtml() {
        String html = AuditLogView.render("<script>", false, "");

        assertFalse(html.contains("<script>"));
        assertTrue(html.contains("&lt;script&gt;"));
    }

    @Test
    void rendersEmptyResultMessage() {
        String html = AuditLogView.render("unknown", false,"No audit entries match the selected user.");

        assertTrue(html.contains("No audit entries match the selected user."));
    }

    @Test
    void coversPrivateConstructor() throws Exception {
        var constructor = AuditLogView.class.getDeclaredConstructor();

        constructor.setAccessible(true);

        assertNotNull(constructor.newInstance());
    }
}