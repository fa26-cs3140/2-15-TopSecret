package org.model;

/** A mission an agent has been assigned to; current is false once the agent is no longer on it. */
public record MissionHistoryEntry(int missionId, String title, boolean current) {
}
