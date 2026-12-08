package org.view;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class FormViewTest {

    private static final List<FormField> FIELDS = List.of(
            new FormField("title", "Title", FormField.Kind.TEXT, true),
            new FormField("date", "Date", FormField.Kind.DATE, true),
            new FormField("text", "Text", FormField.Kind.TEXTAREA, false));

    @Test
    void newFormPostsToActionWithEmptyInputs() {
        String html = FormView.form("/briefs/new", FIELDS, Map.of(), null);

        assertTrue(html.contains("<form method=\"post\" action=\"/briefs/new\">"));
        assertTrue(html.contains("name=\"title\""));
        assertTrue(html.contains("name=\"date\""));
        assertTrue(html.contains("<textarea"));
        assertFalse(html.contains("value=\"x"));
    }

    @Test
    void editFormIsFilledWithEscapedValues() {
        String html = FormView.form("/briefs/1/edit", FIELDS,
                Map.of("title", "Op <Sandtrap> \"1\"", "text", "Bug & listen"), null);

        assertTrue(html.contains("value=\"Op &lt;Sandtrap&gt; &quot;1&quot;\""));
        assertTrue(html.contains(">Bug &amp; listen</textarea>"));
    }

    @Test
    void labelsEveryInputAndMarksRequiredFields() {
        String html = FormView.form("/briefs/new", FIELDS, Map.of(), null);

        assertTrue(html.contains("<label for=\"title\">Title</label>"));
        assertTrue(html.contains("type=\"date\""));
        assertEquals(2, html.split("required").length - 1);
    }

    @Test
    void showsErrorOnlyWhenGiven() {
        assertTrue(FormView.form("/briefs/new", FIELDS, Map.of(), "Date is invalid.").contains("Date is invalid."));
        assertFalse(FormView.form("/briefs/new", FIELDS, Map.of(), null).contains("role=\"alert\""));
    }

    @Test
    void usesNoStylesOrScripts() {
        String html = FormView.form("/briefs/new", FIELDS, Map.of(), "Bad");

        assertFalse(html.contains("style="));
        assertFalse(html.contains("<script"));
    }

    @Test
    void selectListsItsOptionsAndMarksTheCurrentValue() {
        List<FormField> fields = List.of(
                new FormField("status", "Status", FormField.Kind.SELECT, true, List.of("Active", "R&R")));

        String edit = FormView.form("/agents/1/edit", fields, Map.of("status", "R&R"), null);
        assertTrue(edit.contains("<select id=\"status\" name=\"status\" required>"));
        assertTrue(edit.contains("<option value=\"Active\">Active</option>"));
        assertTrue(edit.contains("<option value=\"R&amp;R\" selected>R&amp;R</option>"));

        String blank = FormView.form("/agents/new", fields, Map.of(), null);
        assertTrue(blank.contains("<option value=\"\">Choose one</option>"));
        assertFalse(blank.contains("selected"));
    }
    @Test
    void inactiveMissionAgentsAreReadOnlyWhileOtherFieldsRemainEditable() {
        String form = FormView.form("/missions/1/edit",
                org.controller.RecordForms.fieldsFor(org.model.RecordType.MISSION),
                java.util.Map.of("title", "Recon", "active", "false", "agentIds", ""), null);
        String agentInput = form.lines().filter(line -> line.contains("name=\"agentIds\"")).findFirst().orElseThrow();
        assertTrue(agentInput.contains("readonly"));
        assertFalse(form.lines().filter(line -> line.contains("name=\"title\"")).findFirst().orElseThrow().contains("readonly"));
    }

    @Test
    void checkboxAttributesHaveValidHtmlSeparators() {
        String form = FormView.form("/save", java.util.List.of(
                new FormField("active", "Active", FormField.Kind.CHECKBOX, false)),
                java.util.Map.of("active", "true"), null);
        assertTrue(form.contains("name=\"active\" value=\"true\""));
    }

}
