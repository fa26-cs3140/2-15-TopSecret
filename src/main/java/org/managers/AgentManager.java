package org.managers;

import org.model.Agent;
import org.model.AgentStatus;
import org.model.MissionHistoryEntry;
import org.controller.DebugHelper;

import java.io.BufferedReader;
import java.io.FileReader;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;

public class AgentManager extends IDatabaseManager<Agent>
{
    /**
     * Table Schema
     * CREATE TABLE agents (id INTEGER PRIMARY KEY, 
     * name TEXT NOT NULL, dateOfBirth DATE NOT NULL, dateOfDeath DATE,
     * notes TEXT, facilityId INTEGER, status TEXT (Active, Inactive or Dead),
     * FOREIGN KEY (facilityId) REFERENCES facilities (id)
     */
    private final String tableName = "agents";
    private final String[] columnNames = { "id", "name", "dateOfBirth", "dateOfDeath", "notes", "facilityId", "status" };

    public AgentManager(String url)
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
     * 0. id, 1. name, 2. dataOfBirth, 3. dateOfDeath*, 4. notes*, 5. facilityId, 6. status
     * Starred entries can be null
     */
    @Override 
    public String[] getColumnNames()
    {
        return this.columnNames;
    }

    /**
     * Returns an array of Agent objects that match the key in the column.
     */
    @Override 
    public List<Agent> getRecords(String column, String key)
    {
        if (!java.util.Arrays.asList(columnNames).contains(column)) {
            throw new IllegalArgumentException("Unknown agent column.");
        }
        List<Agent> agents = new ArrayList<>();
        String sql = "SELECT * FROM agents WHERE " + column + " LIKE ? ORDER BY id";
        try (Connection c = connect(); var statement = c.prepareStatement(sql)) {
            statement.setString(1, key);
            try (ResultSet rs = statement.executeQuery()) {
                while (rs.next()) {
                    agents.add(new Agent(
                                rs.getInt(this.columnNames[0]),
                                rs.getString(this.columnNames[1]),
                                rs.getString(this.columnNames[2]),
                                rs.getString(this.columnNames[3]),
                                rs.getString(this.columnNames[4]),
                                rs.getInt(this.columnNames[5]),
                                status(rs.getString(this.columnNames[6]), rs.getString(this.columnNames[3]))
                                ));
                }
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Unable to read agents.", e);
        }

        return agents;
    }

    /**
     * Adds a record to the databse, taking in a Agent object as its value.
     *
     * Returns a copy of the Agent object with the correct ID
     */
    @Override
    public Agent addRecord(Agent value)
    {
        String name = value.getName();
        String dateOfBirth = value.getDateOfBirth();
        String dateOfDeath = value.getDateOfDeath();
        String notes = value.getNotes();
        int facilityId = value.getFacilityId();
        AgentStatus status = value.getStatus();
        int id = this.insert("INSERT INTO " + this.tableName + 
                             " (%s, %s, %s, %s, %s, %s) "
                             .formatted(this.columnNames[1], this.columnNames[2], this.columnNames[3],
                                        this.columnNames[4], this.columnNames[5], this.columnNames[6])
                             + "VALUES (?, ?, ?, ?, ?, ?)",
                             name, dateOfBirth, dateOfDeath, notes, facilityId, status.getLabel()
                );
        return new Agent(id, name, dateOfBirth, dateOfDeath, notes, facilityId, status);
    }

    /**
     * Adds a record to the database, constructs an agent from input title, date, and text
     *
     * Returns a copy of the generated faclity object with the correct ID
     */
    public Agent addRecord(String name, String dateOfBirth, String dateOfDeath, String notes, int facilityId)
    {
        // Build the model first so invalid data is rejected before it is saved.
        // We can pass a dummy ID into the temporary facility object
        Agent agent = new Agent(1, name, dateOfBirth, dateOfDeath, notes, facilityId);
        return this.addRecord(agent);
    }

    /**
     * Updates a record in the database. Finds the record by checking the key in checkColumn
     * and updates the value stored in changeColumn with the input value
     */
    @Override 
    public Boolean updateRecord(String checkColumn, String key, String changeColumn, String value)
    {
        if (this.columnNames[6].equals(changeColumn)) {
            value = AgentStatus.fromLabel(value).getLabel(); // only a known status is saved
        }
        return this.updateColumn(checkColumn, key, changeColumn, value);
    }

    // TODO: Remove tableName as a parameter
    /**
     * Imports a file containing tab separated values into a database.
     * Does not check to see if file is formatted correctly
     * Returns the nuumber of records added to the database
     * NOTE: Assumes the existence of a header to skip
     *
     * NOTE: This function is unique in that only the first two parameters are necessary,
     * so make sure to check that the length of the data array actually contains the necessary
     * data to import if necessary (i.e. date of death and notes). FacilityID must always be
     * included
     */
    @Override
    public int importTSV(String pathToTSV, String tableName, String dirOut, String dbOutName) throws IOException
    {
        if (pathToTSV == null || pathToTSV.isBlank()) {
            throw new IOException("TSV path cannot be blank.");
        }
        // Remove trailing slashes from pathToTSV in an effort to reduce error
        if (pathToTSV.charAt(pathToTSV.length() - 1) == '\\' ||
                pathToTSV.charAt(pathToTSV.length() - 1) == '/')
        {
            String tmp = pathToTSV.substring(0, pathToTSV.length() - 1);
            pathToTSV = tmp;
        }

        // Make sure JDBC exists
        try { Class.forName("org.sqlite.JDBC"); } catch (ClassNotFoundException e) {
            e.printStackTrace();
        }

        // Check if directory and/or tsv exists
        if (!Files.exists(Path.of(dirOut))) return 0;
        if (!Files.exists(Path.of(pathToTSV))) return 0;

        this.createTable();
        BufferedReader reader = new BufferedReader(new FileReader(pathToTSV));
        String readText;

        // Skip header
        reader.readLine();

        int numRecords = 0;
        while ((readText = reader.readLine()) != null)
        {
            // Each column should correspond with the requisite value, apart from id
            // -1 keeps empty columns so blank date of death / notes still line up
            String[] data = readText.split("\t", -1);
            if (readText.isBlank()) continue;

            String name = data[0];
            String dateOfBirth = data[1];
            String dateOfDeath = data[2].isBlank() ? null : data[2];
            String notes = data[3].isBlank() ? null : data[3];
            int facilityId = Integer.parseInt(data[4].trim());

            this.addRecord(name, dateOfBirth, dateOfDeath, notes, facilityId) ;
            numRecords++;
        }

        reader.close();
        return numRecords;
    }

    // Every mission the agent has been assigned to, current and past, in mission ID order.
    public List<MissionHistoryEntry> getMissionHistory(int agentId)
    {
        return new MissionHistoryStore(this.url).findForAgent(agentId);
    }

    /**
     * Private helper functions defined below
     */
    @Override
    public void createTable()
    {
        try (Connection c = connect(); Statement s = c.createStatement()) {
            s.execute("CREATE TABLE IF NOT EXISTS %s (%s INTEGER PRIMARY KEY, %s TEXT NOT NULL, %s DATE NOT NULL, "
                    .formatted(this.tableName, this.columnNames[0], this.columnNames[1], this.columnNames[2])
                    + "%s DATE, %s TEXT, %s INTEGER, %s TEXT, FOREIGN KEY (%s) REFERENCES facilities (id) )"
                    .formatted(this.columnNames[3], this.columnNames[4], this.columnNames[5], this.columnNames[6],
                            this.columnNames[5]));
            addStatusColumn(s);
        } catch (SQLException e) {
            DebugHelper.debugPrintln(e.getMessage());
        }
    }

    // A row saved without a status (written outside this class) gets the default one.
    private static AgentStatus status(String label, String dateOfDeath)
    {
        return label == null ? AgentStatus.defaultFor(dateOfDeath) : AgentStatus.fromLabel(label);
    }

    // Databases made before HW8 have no status column. Adds it and fills in only the missing
    // statuses (Dead with a date of death, otherwise Active), so a status set later is kept.
    private void addStatusColumn(Statement s) throws SQLException
    {
        boolean hasStatus = false;
        try (ResultSet columns = s.executeQuery("PRAGMA table_info(" + this.tableName + ")")) {
            while (columns.next()) {
                hasStatus |= columns.getString("name").equals(this.columnNames[6]);
            }
        }
        if (!hasStatus) {
            s.execute("ALTER TABLE " + this.tableName + " ADD COLUMN " + this.columnNames[6] + " TEXT");
        }
        s.execute("UPDATE " + this.tableName + " SET status = CASE WHEN dateOfDeath IS NULL THEN '"
                + AgentStatus.ACTIVE.getLabel() + "' ELSE '" + AgentStatus.DEAD.getLabel()
                + "' END WHERE status IS NULL");
    }
}
