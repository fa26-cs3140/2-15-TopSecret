package org.managers;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.io.IOException;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.util.ArrayList;
import java.util.List;

import org.model.Mission;
import org.model.Mission.MissionRuleId;
import org.model.Facility;
import org.model.Agent;
import org.model.Brief;

import org.controller.DebugHelper;

public class MissionManager extends IDatabaseManager<Mission>
{
    /**
     * I am using joing tables for this, the missions table cannot alone manage multiple
     * briefs and agents. All methods will be designed to reflect this. Ergo this class will look
     * rather different in its implementations than the other ones - Zaid
     *
     * Table Schema
     * CREATE TABLE IF NOT EXISTS missions 
     * (
     * id INTEGER PRIMARY KEY, 
     * title TEXT NOT NULL, 
     * facilityId INTEGER NOT NULL,
     * ruleId INTEGER NOT NULL,
     *
     * CONSTRAINT fk_facility FOREIGN KEY (facilityId) REFERENCES facilities(id) ON DELETE CASCADE,
     *
     * )
     */

    /**
     * Junction Table Schemas:
     * Briefs:
     * CREATE TABLE IF NOT EXISTS j_mission_briefs
     * (
     * missionId INTEGER,
     * briefId INTEGER,
     * PRIMARY KEY (missionId, briefId),
     * FOREIGN KEY (missionId) REFERENCES missions(id) ON DELETE CASCADE,
     * FOREIGN KEY (briefId) REFERENCES briefs(id) ON DELETE CASCADE
     * )
     *
     * Agents:
     * CREATE TABLE IF NOT EXISTS j_mission_agents
     * (
     * missionId INTEGER,
     * agentId INTEGER,
     * PRIMARY KEY (missionId, agentId),
     * FOREIGN KEY (missionId) REFERENCES missions(id) ON DELETE CASCADE,
     * FOREIGN KEY (agentId) REFERENCES agents(id) ON DELETE CASCADE
     * )
     */
    private final String tableName = "missions";
    private final String juncBriefTableName = "j_mission_briefs";
    private final String juncAgentTableName = "j_mission_agents";
    private final String[] columns = { "id", "title", "facilityId", "ruleId", "active" };

    public MissionManager(String url)
    {
        if (url == null || url.isBlank()) {
            throw new IllegalArgumentException("Database URL cannot be blank.");
        }
        this.url = url;
    }

    @Override
    public String getURL()
    {
        return this.url;
    }

    @Override
    public String getTableName()
    {
        return this.tableName;
    }

    /**
     * Columns contain data formatted as follows
     * 0. id, 1. title, 2. briefIds*, 3. agentIds, 4. facilityIds
     * Starried entries can be null
     */
    @Override 
    public String[] getColumnNames()
    {
        return this.columns;
    }

    // TODO: Finish this function, redesign to work with junction tables
    /**
     * Returns an array of Mission objects that match the key in the column
     */
    @Override 
    public List<Mission> getRecords(String column, String key)
    {
        if (!java.util.Arrays.asList(columns).contains(column)) {
            throw new IllegalArgumentException("Unknown mission column.");
        }
        List<Mission> missions = new ArrayList<>();
        String sql = "SELECT * FROM missions WHERE " + column + " LIKE ? ORDER BY id";
        try (Connection connection = connect(); var statement = connection.prepareStatement(sql)) {
            statement.setString(1, key);
            try (ResultSet rs = statement.executeQuery()) {
                while (rs.next())
                {
                    int id = rs.getInt(this.columns[0]);
                    String title = rs.getString(this.columns[1]);
                    int facilityId = Integer.parseInt(rs.getString(this.columns[2]));
                    int missionRuleId = rs.getInt(this.columns[3]);
                    boolean active = rs.getInt(this.columns[4]) > 0;
                    int[] briefIds = getJuncBriefIds(connection, id);
                    int[] agentIds = getJuncAgentIds(connection, id);
                    missions.add(new Mission(id, title, briefIds, agentIds, facilityId, missionRuleId, active));
                }
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Unable to read missions.", e);
        }
        return missions;
    }

    private int[] getJuncBriefIds(Connection connection, int missionId) {
        return junctionIds(connection, juncBriefTableName, "briefId", missionId);
    }

    private int[] getJuncAgentIds(Connection connection, int missionId) {
        return junctionIds(connection, juncAgentTableName, "agentId", missionId);
    }

    private static int[] junctionIds(Connection connection, String table, String column, int missionId) {
        List<Integer> ids = new ArrayList<>();
        try (var statement = connection.prepareStatement("SELECT " + column + " FROM " + table
                + " WHERE missionId = ? ORDER BY " + column)) {
            statement.setInt(1, missionId);
            try (ResultSet rows = statement.executeQuery()) {
                while (rows.next()) {
                    ids.add(rows.getInt(column));
                }
            }
        } catch (SQLException failure) {
            throw new IllegalStateException("Unable to read mission assignments.", failure);
        }
        return ids.stream().mapToInt(Integer::intValue).toArray();
    }

    // TODO: Add records to junction tables to match IDs
/**
 * addRecord() + Overloads
 */

    // TODO: Test
    /**
     * Adds a record to the databse, taking in a Mission object as its value.
     */
    @Override
    public Mission addRecord(Mission value)
    {
        if (!this.tableExists(this.tableName)) createTable();
        String title = value.getTitle();
        int[] briefIdsInts = value.getBriefIds();
        int[] agentIdsInts = value.getAgentIds();
        int facilityId = value.getFacilityId();
        int ruleId = value.getMissionRule();
        boolean active = value.isActive();

        // We need to do some extra formatting and parsing to
        // properly insert the mutliple values of briefs and agents
        // assigned to a mission
        String briefIds = "";
        for (int i = 0; i < briefIdsInts.length; i++)
        {
            briefIds += briefIdsInts[i];
            if (i < briefIdsInts.length - 1) briefIds += ",";
        }

        String agentIds = "";
        for (int i = 0; i < agentIdsInts.length; i++)
        {
            agentIds += agentIdsInts[i];
            if (i < agentIdsInts.length - 1) agentIds += ",";
        }

        // Note the override on insert()
        int id = this.insert("INSERT INTO " + this.tableName + 
                             " (%s, %s, %s, %s) "
                             .formatted(this.columns[1],
                                        this.columns[2],
                                        this.columns[3],
                                        this.columns[4])
                             + "VALUES (?, ?, ?, ?)",
                             title, facilityId, briefIds, agentIds, ruleId, active // Note: It is imperative that this order is maintained for formatting purposes
                            );

        // Now that we have all the data, we are good to go!
        return new Mission(id, title, briefIdsInts, agentIdsInts, facilityId, ruleId, active);
    }

    // TODO: Implement functionality with mission rules 
    // Special override to make sure junction tables are kept up to date
    @Override 
    protected int insert(String query, Object... values)
    {
        String insertBriefSql = "INSERT INTO %s (%s, %s) VALUES (?, ?)".formatted(this.juncBriefTableName, "missionId", "briefId");
        String insertAgentSql = "INSERT INTO %s (%s, %s) VALUES (?, ?)".formatted(this.juncAgentTableName, "missionId", "agentId");

        // Add to junction tables first
        try (Connection c = connect(); PreparedStatement pstmt = c.prepareStatement(query) )
        {
            // Take this slowly
            c.setAutoCommit(false);
            int genMissionId = -1;
            // Get briefIds
            int[] briefIds = parseIdList((String) values[2]);

            // Get agentIds
            int[] agentIds = parseIdList((String) values[3]);

            // Get the statement working
            pstmt.setString(1, (String) values[0]); // title
            pstmt.setInt(2, (Integer) values[1]); // facilityId
            pstmt.setInt(3, (Integer) values[4]); // ruleId
            pstmt.setInt(4, (Boolean) values[5] ? 1 : 0); // active
            pstmt.executeUpdate();

            // Get new missionId as a key
            try (ResultSet rs = pstmt.getGeneratedKeys())
            {
                if (rs.next()) 
                {
                    genMissionId = rs.getInt(1);
                    DebugHelper.debugPrintln("Got mission id: " + genMissionId);
                }
            }

            // Now we can work on adding briefs and agents
            // Update brief junction
            if (genMissionId != -1 && briefIds != null)
            {
                try (PreparedStatement jstmt = c.prepareStatement(insertBriefSql))
                {

                    for (int briefId : briefIds)
                    {
                        jstmt.setInt(1, genMissionId);
                        jstmt.setInt(2, briefId);
                        jstmt.addBatch();
                        DebugHelper.debugPrintln("Added breifId: %d to missionId: %d ".formatted(briefId, genMissionId));
                    }
                    jstmt.executeBatch();
                    DebugHelper.debugPrintln("Executed brief batch successfully!");
                }
            }
            // Update agent junction
            if (genMissionId != -1 && agentIds != null)
            {
                try (PreparedStatement jstmt = c.prepareStatement(insertAgentSql))
                {
                    for (int agentId : agentIds)
                    {
                        jstmt.setInt(1, genMissionId);
                        jstmt.setInt(2, agentId);
                        jstmt.addBatch();
                        DebugHelper.debugPrintln("Added agentId: %d to missionId: %d ".formatted(agentId, genMissionId));
                    }
                    jstmt.executeBatch();
                    DebugHelper.debugPrintln("Executed agent batch successfully!");
                }
                new MissionHistoryStore(this.url).record(c, genMissionId, agentIds);
            }
            // We good
            c.commit();
            DebugHelper.debugPrintln("Comitted changes.");
            return genMissionId;
        }
        catch (SQLException e)
        {
            DebugHelper.debugPrintln(e.getMessage());
            return 0;
        }

        // Then we can just add the rest to the main table as normal
        // TODO: Update getRecords() to pull information from all tables when constructing a return Mission object
        // return super.insert(query, values[1], values[2]);
    }
    
    /**
     * Adds a record to the database, constructs a brief from input title, date, and text
     */
    public Mission addRecord(String title, int[] briefIds, int[] agentIds, int facilityId, int rule, boolean active) 
    {
        Mission mission = new Mission(1, title, briefIds, agentIds, facilityId, rule, active);
        return this.addRecord(mission);
    }

/**
 * End addRecord()
 */

    /**
     * Updates a record in the database. Finds the record by checking the key in checkColumn
     * and updates the value stored in changeColumn with the input value
     */
    @Override 
    public Boolean updateRecord(String checkColumn, String key, String changeColumn, String value)
    {
        return this.updateColumn(checkColumn, key, changeColumn, value);
    }

    // "1,2" -> {1, 2}; an empty list (a mission with no briefs or agents) -> {}.
    private static int[] parseIdList(String ids)
    {
        return java.util.Arrays.stream(ids.split(",")).map(String::trim).filter(id -> !id.isEmpty())
                .mapToInt(Integer::parseInt).toArray();
    }

    /**
     * Replaces the briefs and agents assigned to a mission (used when a mission is edited).
     * Runs as one transaction, so a bad ID leaves the old assignments in place.
     */
    public void replaceAssignments(int missionId, int[] briefIds, int[] agentIds)
    {
        try (Connection c = connect())
        {
            c.setAutoCommit(false);
            try
            {
                replaceJunctionRows(c, this.juncBriefTableName, "briefId", missionId, briefIds);
                replaceJunctionRows(c, this.juncAgentTableName, "agentId", missionId, agentIds);
                new MissionHistoryStore(this.url).record(c, missionId, agentIds);
                c.commit();
            }
            catch (SQLException e)
            {
                c.rollback();
                throw e;
            }
        }
        catch (SQLException e)
        {
            throw new IllegalArgumentException("The database rejected the assignments: " + e.getMessage());
        }
    }

    private static void replaceJunctionRows(Connection c, String table, String idColumn, int missionId, int[] ids)
            throws SQLException
    {
        try (PreparedStatement delete = c.prepareStatement("DELETE FROM " + table + " WHERE missionId = ?");
             PreparedStatement insert = c.prepareStatement(
                     "INSERT INTO " + table + " (missionId, " + idColumn + ") VALUES (?, ?)"))
        {
            delete.setInt(1, missionId);
            delete.executeUpdate();
            for (int id : ids)
            {
                insert.setInt(1, missionId);
                insert.setInt(2, id);
                insert.executeUpdate();
            }
        }
    }

    // TODO: Implement
    /**
     * Imports a file containing tab separated values into a database.
     * Does not check to see if file is formatted correctly
     * Returns the number of records added to the database
     * NOTE: Assumes the existence of a header to skip
     */
    @Override
    public int importTSV(String pathToTSV, String tableName, String dirOut, String dbOutName) throws IOException
    {
        return 0;
    }

/**
 * Private helper functions defined below
 */ 
    /**
     * Note the Table Schemas:
     *
     * Table Schema
     * CREATE TABLE missions 
     * (
     * id INTEGER PRIMARY KEY, 
     * title TEXT NOT NULL, 
     * facilityId INTEGER NOT NULL,
     * ruleId INTEGER NOT NULL,
     *
     * CONSTRAINT fk_facility FOREIGN KEY (facilityId) REFERENCES facilities(id) ON DELETE CASCADE,
     * )
     */

    /**
     * Junction Table Schemas:
     * Briefs:
     * CREATE TABLE IF NOT EXISTS j_mission_briefs
     * (
     * missionId INTEGER,
     * briefId INTEGER,
     * PRIMARY KEY (missionId, briefId),
     * FOREIGN KEY (missionId) REFERENCES missions(id) ON DELETE CASCADE,
     * FOREIGN KEY (briefId) REFERENCES briefs(id) ON DELETE CASCADE
     * )
     *
     * Agents:
     * CREATE TABLE IF NOT EXISTS j_mission_agents
     * (
     * missionId INTEGER,
     * agentId INTEGER,
     * PRIMARY KEY (missionId, agentId),
     * FOREIGN KEY (missionId) REFERENCES missions(id) ON DELETE CASCADE,
     * FOREIGN KEY (agentId) REFERENCES agents(id) ON DELETE CASCADE
     * )
     */
    @Override 
    public void createTable()
    {
        String missionSchema = """
                        CREATE TABLE IF NOT EXISTS %s
                        (
                         %s INTEGER PRIMARY KEY,
                         %s TEXT NOT NULL,
                         %s INTEGER NOT NULL,
                         %s INTEGER NOT NULL,
                         %s INTEGER NOT NULL DEFAULT 1 CHECK (%s IN (0, 1)),
                         
                         CONSTRAINT fk_facility FOREIGN KEY (%s) REFERENCES facilities(id) ON DELETE CASCADE
                        )
                        """.formatted(
                            this.tableName,

                            this.columns[0], // id
                            this.columns[1], // title
                            this.columns[2], // facilityId
                            this.columns[3], // ruleId
                            this.columns[4], this.columns[4], // active (appears twice in one line)
                                                              //
                            this.columns[2] // facilityId
                            );

        String juncAgentSchema = """
                                CREATE TABLE IF NOT EXISTS j_mission_agents
                                (
                                missionId INTEGER,
                                agentId INTEGER,
                                PRIMARY KEY (missionId, agentId),
                                FOREIGN KEY (missionId) REFERENCES missions(id) ON DELETE CASCADE,
                                FOREIGN KEY (agentId) REFERENCES agents(id) ON DELETE CASCADE
                                )
                                """;

        String juncBriefSchema = """
                                 CREATE TABLE IF NOT EXISTS j_mission_briefs
                                 (
                                 missionId INTEGER,
                                 briefId INTEGER,
                                 PRIMARY KEY (missionId, briefId),
                                 FOREIGN KEY (missionId) REFERENCES missions(id) ON DELETE CASCADE,
                                 FOREIGN KEY (briefId) REFERENCES briefs(id) ON DELETE CASCADE
                                 )
                                 """;

        try (Connection c = connect(); Statement s = c.createStatement()) {
            s.addBatch(missionSchema);
            s.addBatch(juncAgentSchema);
            s.addBatch(juncBriefSchema);
            s.executeBatch();
            boolean rules = false;
            boolean activity = false;
            try (ResultSet columns = s.executeQuery("PRAGMA table_info(missions)")) {
                while (columns.next()) {
                    rules |= columns.getString("name").equals("ruleId");
                    activity |= columns.getString("name").equals("active");
                }
            }
            if (!rules) {
                s.execute("ALTER TABLE missions ADD COLUMN ruleId INTEGER NOT NULL DEFAULT 1");
            }
            if (!activity) {
                s.execute("ALTER TABLE missions ADD COLUMN active INTEGER NOT NULL DEFAULT 1 CHECK (active IN (0, 1))");
            }
        } catch (SQLException e)
        {
            DebugHelper.debugPrintln(e.getMessage());
            return;
        }
        // Needs j_mission_agents, so it comes after the tables above.
        new MissionHistoryStore(this.url).createTable();
        try (Connection c = connect(); Statement statement = c.createStatement()) {
            statement.execute("CREATE TRIGGER IF NOT EXISTS inactive_mission_insert_guard "
                    + "BEFORE INSERT ON j_mission_agents "
                    + "WHEN (SELECT active FROM missions WHERE id = NEW.missionId) = 0 "
                    + "BEGIN SELECT RAISE(ABORT, 'Inactive missions cannot have agents assigned.'); END");
            statement.execute("CREATE TRIGGER IF NOT EXISTS inactive_mission_update_guard "
                    + "BEFORE UPDATE OF missionId ON j_mission_agents "
                    + "WHEN (SELECT active FROM missions WHERE id = NEW.missionId) = 0 "
                    + "BEGIN SELECT RAISE(ABORT, 'Inactive missions cannot have agents assigned.'); END");
            statement.execute("CREATE TRIGGER IF NOT EXISTS inactive_mission_cleanup "
                    + "AFTER UPDATE OF active ON missions WHEN NEW.active = 0 BEGIN "
                    + "INSERT OR IGNORE INTO agent_mission_history (agentId, missionId) "
                    + "SELECT agentId, missionId FROM j_mission_agents WHERE missionId = NEW.id AND agentId IS NOT NULL; "
                    + "DELETE FROM j_mission_agents WHERE missionId = NEW.id; END");
            // History was backfilled above; reconcile databases that already had inactive assignments.
            boolean agentsExist;
            try (ResultSet tables = statement.executeQuery("SELECT 1 FROM sqlite_master WHERE type='table' AND name='agents'")) {
                agentsExist = tables.next();
            }
            if (agentsExist) {
                statement.execute("DELETE FROM j_mission_agents WHERE missionId IN (SELECT id FROM missions WHERE active = 0)");
                boolean statusesExist;
                try (ResultSet columns = statement.executeQuery("SELECT 1 FROM pragma_table_info('agents') WHERE name='status'")) {
                    statusesExist = columns.next();
                }
                if (statusesExist) {
                    statement.execute("CREATE TRIGGER IF NOT EXISTS inactive_agent_cleanup "
                            + "AFTER UPDATE OF status ON agents WHEN NEW.status <> 'Active' BEGIN "
                            + "INSERT OR IGNORE INTO agent_mission_history (agentId, missionId) "
                            + "SELECT agentId, missionId FROM j_mission_agents WHERE agentId = NEW.id; "
                            + "DELETE FROM j_mission_agents WHERE agentId = NEW.id; END");
                }
            }
        } catch (SQLException failure) {
            throw new IllegalStateException("Unable to initialize mission activity constraints.", failure);
        }
    }

    /**
     * Made junction tables to keep track of the various briefIds and agentIds that can be assigned
     * to a single mission. Invoke this function whenever you need to insert a record or else
     * database itnegrity wont be kept. - Zaid
     */
}
