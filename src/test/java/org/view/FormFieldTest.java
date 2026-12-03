package org.view;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class FormFieldTest {

    @Test
    void keepsNameLabelKindAndRequired() {
        FormField field = new FormField("title", "Title", FormField.Kind.TEXT, true);

        assertEquals("title", field.name());
        assertEquals("Title", field.label());
        assertEquals(FormField.Kind.TEXT, field.kind());
        assertTrue(field.required());
    }

    @Test
    void rejectsMissingNameLabelOrKind() {
        assertThrows(IllegalArgumentException.class, () -> new FormField(null, "Title", FormField.Kind.TEXT, true));
        assertThrows(IllegalArgumentException.class, () -> new FormField(" ", "Title", FormField.Kind.TEXT, true));
        assertThrows(IllegalArgumentException.class, () -> new FormField("title", null, FormField.Kind.TEXT, true));
        assertThrows(IllegalArgumentException.class, () -> new FormField("title", "", FormField.Kind.TEXT, true));
        assertThrows(IllegalArgumentException.class, () -> new FormField("title", "Title", null, true));
    }

    @Test
    void selectKeepsItsOptionsAndOtherKindsHaveNone() {
        FormField select = new FormField("status", "Status", FormField.Kind.SELECT, true, List.of("Active", "Dead"));

        assertEquals(List.of("Active", "Dead"), select.options());
        assertEquals(List.of(), new FormField("title", "Title", FormField.Kind.TEXT, true).options());
        assertEquals(List.of(), new FormField("title", "Title", FormField.Kind.TEXT, true, null).options());
    }

    @Test
    void onlySelectFieldsHaveOptions() {
        assertThrows(IllegalArgumentException.class,
                () -> new FormField("status", "Status", FormField.Kind.SELECT, true));
        assertThrows(IllegalArgumentException.class,
                () -> new FormField("title", "Title", FormField.Kind.TEXT, true, List.of("Active")));
    }

    @Test
    void selectorLabelsKeepStableValuesAndRejectUnknownMappings() {
        var field = new FormField("ruleId", "Rules", FormField.Kind.SELECT, true,
                List.of("1", "2"), java.util.Map.of("1", "Moscow Rules", "2", "London Rules"));
        assertEquals("Moscow Rules", field.optionLabels().get("1"));
        String html = FormView.form("/missions/new", List.of(field), java.util.Map.of("ruleId", "2"), null);
        assertTrue(html.contains("value=\"2\" selected>London Rules"));
        assertFalse(html.contains("value=\"London Rules\""));
        assertThrows(IllegalArgumentException.class, () -> new FormField("x", "X", FormField.Kind.SELECT,
                true, List.of("1"), java.util.Map.of("2", "Unknown")));
    }
}
