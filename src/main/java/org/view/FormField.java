package org.view;

import java.util.List;

// One input on a create/edit form. The controller decides which fields a record type has;
// FormView turns them into HTML.
public record FormField(String name, String label, Kind kind, boolean required, List<String> options) {

    // How the field is entered. ID_LIST is a comma-separated list of record IDs.
    // SELECT is a dropdown of the options; every other kind has no options.
    public enum Kind { TEXT, TEXTAREA, DATE, NUMBER, ID_LIST, SELECT, CHECKBOX }

    public FormField {
        if (name == null || name.isBlank() || label == null || label.isBlank() || kind == null) {
            throw new IllegalArgumentException("A form field needs a name, a label and a kind.");
        }
        options = options == null ? List.of() : List.copyOf(options);
        if ((kind == Kind.SELECT) == options.isEmpty()) {
            throw new IllegalArgumentException("Only a SELECT field has options, and it needs at least one.");
        }
    }

    // A field without options (any kind except SELECT).
    public FormField(String name, String label, Kind kind, boolean required) {
        this(name, label, kind, required, List.of());
    }
}
