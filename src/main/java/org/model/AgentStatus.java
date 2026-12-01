package org.model;

import java.util.Arrays;
import java.util.List;

// Whether an agent can work on missions. Only active agents can be assigned to one.
public enum AgentStatus {
    ACTIVE("Active"),
    INACTIVE("Inactive"),
    DEAD("Dead");

    private final String label;

    AgentStatus(String label) {
        this.label = label;
    }

    // The text shown to users and stored in the database.
    public String getLabel() {
        return label;
    }

    public boolean canBeAssigned() {
        return this == ACTIVE;
    }

    // Labels in display order, used as the options of the status dropdown.
    public static List<String> labels() {
        return Arrays.stream(values()).map(AgentStatus::getLabel).toList();
    }

    // The status with this label, ignoring case. Throws when there is none.
    public static AgentStatus fromLabel(String label) {
        return Arrays.stream(values()).filter(status -> status.label.equalsIgnoreCase(label)).findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Status must be one of " + labels() + "."));
    }

    // Status for an agent saved or imported without one: Dead with a date of death, otherwise Active.
    public static AgentStatus defaultFor(String dateOfDeath) {
        return dateOfDeath == null ? ACTIVE : DEAD;
    }
}
