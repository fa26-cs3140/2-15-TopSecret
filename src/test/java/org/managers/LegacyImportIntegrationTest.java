package org.managers;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class LegacyImportIntegrationTest {
    @TempDir Path directory;

    @Test
    void startupImportManagersNormalizeTrailingSeparatorsWithoutTruncatingFilenames() throws Exception {
        String url = "jdbc:sqlite:" + directory.resolve("legacy.db");
        var facilities = new FacilityManager(url);
        facilities.createTable();
        var agents = new AgentManager(url);
        agents.createTable();
        var briefs = new BriefManager(url);
        briefs.createTable();
        for (IDatabaseManager<?> manager : java.util.List.of(facilities, agents, briefs)) {
            String table = manager.getTableName();
            assertTrue(manager.importTSV("data/" + table + ".tsv/", table, directory.toString(), "legacy.db") > 0);
            assertFalse(manager.getRecords("id", "%").isEmpty());
            assertThrows(IOException.class, () -> manager.importTSV("", table, directory.toString(), "legacy.db"));
            assertThrows(IOException.class, () -> manager.importTSV(null, table, directory.toString(), "legacy.db"));
        }
    }
}
