package org.managers;

import org.model.Brief;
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

public class BriefManager extends IDatabaseManager<Brief>
{
    /**
     * Table Schema
     * CREATE TABLE briefs (ID INTEGER PRIMARY KEY, Title TEXT, Date DATE, Text TEXT)
     */
    private final String tableName = "briefs";
    private final String[] columnNames = { "id", "title", "date", "text", "mission_id" };

    public BriefManager(String url) 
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
     * 0. id, 1. title, 2. date, 3. text, 4. mission_id*
     * Starried entries can be null
     */
    @Override 
    public String[] getColumnNames()
    {
        return this.columnNames;
    }

    /**
     * Returns an array of Brief objects that match the key in the column.
     */
    @Override 
    public List<Brief> getRecords(String column, String key) 
    {
        if (!java.util.Arrays.asList(columnNames).contains(column)) {
            throw new IllegalArgumentException("Unknown brief column.");
        }
        List<Brief> briefs = new ArrayList<>();
        String sql = "SELECT * FROM briefs WHERE " + column + " LIKE ? ORDER BY id";
        try (Connection c = connect(); var statement = c.prepareStatement(sql)) {
            statement.setString(1, key);
            try (ResultSet rs = statement.executeQuery()) {
                while (rs.next()) {
                    briefs.add(new Brief(rs.getInt("id"), rs.getString("title"), rs.getString("date"),
                            rs.getString("text"), (Integer) rs.getObject("mission_id")));
                }
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Unable to read briefs.", e);
        }

        return briefs;
    }

    public List<Brief> getMissionBriefs(int missionId) {
        List<Brief> briefs = new ArrayList<>();

        String sql = "SELECT b.* FROM briefs b "
                        + "JOIN j_mission_briefs j ON b.id = j.briefId "
                        + "WHERE j.missionId = ? ORDER BY b.id";

        try (Connection connection = connect();
             var statement = connection.prepareStatement(sql)) {
            statement.setInt(1, missionId);

            try (ResultSet rows = statement.executeQuery()) {
                while (rows.next()) {
                    briefs.add(new Brief(
                            rows.getInt("id"),
                            rows.getString("title"),
                            rows.getString("date"),
                            rows.getString("text"),
                            (Integer) rows.getObject("mission_id")
                    ));
                }
            }
        } catch (SQLException failure) {
            throw new IllegalStateException("Unable to read mission briefs.", failure);
        }

        return briefs;
    }

    /**
     * addRecord() + Overloads
     */

    /**
     * Adds a record to the databse, taking in a Brief object as its value.
     */
    @Override
    public Brief addRecord(Brief value)
    {
        String title = value.getTitle();
        String date = value.getDate();
        String text = value.getText();
        int id = this.insert("INSERT INTO " + this.tableName +
                             " (%s, %s, %s) "
                             .formatted(this.columnNames[1], this.columnNames[2], this.columnNames[3]) +
                             "VALUES (?, ?, ?)", 
                             title, date, text
                             );
        return new Brief(id, title, date, text, null);
    }

    /**
     * Adds a record to the database, constructs a brief from input title, date, and text
     */
    public Brief addRecord(String title, String date, String text) 
    {
        // Build the model first so invalid data is rejected before it is saved.
        // We can pass a dummy ID into the temporary facility object
        Brief brief = new Brief(1, title, date, text, null);
        return this.addRecord(brief);
    }

    /**
     * Updates a record in the database. Finds the record by checking the key in checkColumn
     * and updates the value stored in changeColumn with the input value
     */
    @Override 
    public Boolean updateRecord(String checkColumn, String key, String changeColumn, String value)
    {
        return this.updateColumn(checkColumn, key, changeColumn, value);
    }

    /**
     * Imports a file containing tab separated values into a database.
     * Does not check to see if file is formatted correctly
     * Returns the number of records added to the database
     * NOTE: Assumes the existence of a header to skip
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
            // Each column should correspond with the requisite value, apart from id and mission_id
            String[] data = readText.split("\t");

            String title = data[0];
            String date = data[1];
            String text = data[2];

            this.addRecord(title, date, text);
            numRecords++;
        }

        reader.close();
        return numRecords;
    }

/**
 * Private helper functions defined below
 */
    @Override 
    public void createTable() 
    {
        try (Connection c = connect(); Statement s = c.createStatement()) {
            s.execute(
                    "CREATE TABLE IF NOT EXISTS %s (%s INTEGER PRIMARY KEY, %s TEXT NOT NULL, "
                    .formatted(this.tableName, this.columnNames[0], this.columnNames[1])
                    + "%s DATE NOT NULL, %s TEXT NOT NULL, %s INTEGER UNIQUE)"
                    .formatted(this.columnNames[2], this.columnNames[3], this.columnNames[4])
                    );
        } catch (SQLException e) {
            DebugHelper.debugPrintln(e.getMessage());
        }
    }
}
