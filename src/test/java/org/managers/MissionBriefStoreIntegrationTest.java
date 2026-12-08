package org.managers;

import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.model.*;
import org.model.Mission.MissionRuleId;

import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class MissionBriefStoreIntegrationTest {
    @TempDir Path directory;

    @Test
    void addingBriefPreservesExistingAssignmentsAndCommitsBothAuditEvents() {
        String url = "jdbc:sqlite:" + directory.resolve("records.db");
        var facilities = new FacilityManager(url);
        int facility = facilities.addRecord("HQ", "HQ", 1).getId();
        var briefs = new BriefManager(url);
        briefs.createTable();
        var agents = new AgentManager(url);
        agents.createTable();
        var missions = new MissionManager(url);
        missions.createTable();
        new SqliteUserAccountStore(url).addUser(new UserAccount("admin", true));
        var audit = new AuditLogManager(url);
        int agent = agents.addRecord("Ghost", "1990-01-01", null, null, facility).getId();
        int original = briefs.addRecord("Original", "2020-01-01", "Text").getId();
        int mission = missions.addRecord("Recon", new int[]{original}, new int[]{agent}, facility, MissionRuleId.MOSCOW, true).getId();
        var event = new RecordEditor.AuditEvent("admin", "CREATE", RecordType.BRIEF, LocalDateTime.now());

        int added = new SqliteRecordStore(url).createLinkedBrief(
                new Brief(1, "O'Brien", "2026-12-04", "First\nSecond", null), mission, event);

        assertArrayEquals(new int[]{original, added}, missions.getRecords("id", "%").getFirst().getBriefIds());
        assertArrayEquals(new int[]{agent}, missions.getRecords("id", "%").getFirst().getAgentIds());
        assertEquals("First\nSecond", briefs.getRecords("id", String.valueOf(added)).getFirst().getText());
        assertEquals(List.of("CREATE", "UPDATE"), audit.getAuditLog().stream().map(AuditLogEntry::getAction).toList());
    }
}
