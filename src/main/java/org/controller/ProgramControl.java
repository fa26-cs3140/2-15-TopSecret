package org.controller;

import java.io.IOException;
import java.util.Arrays;
import java.util.List;
import java.util.Scanner;

import org.managers.*;
import org.model.*;
import org.view.AgencyInterface;
import org.managers.FileHandler;

//Controls the main application logic by connecting the UserInterface, FileHandler, and Cipher classes.
public class ProgramControl {

    private final FileHandler fileHandler;
    private final BriefManager briefManager;
    private final AgentManager agentManager;
    private final FacilityManager facilityManager;
    private final MissionManager missionManager;
    private final AuditLogManager auditLogger;
    private final UserAccountManager userManager;
    private SessionManager webSessions;
    private final String databaseFile = "mission_database.db";
    private final String databaseURL = "jdbc:sqlite:data/" + databaseFile;

    //Creates a ProgramControl using the default data directory.

    public ProgramControl() {
        this.fileHandler = new FileHandler();
        String keyContents = fileHandler.readFile("key.txt");
        if (keyContents == null) {
            throw new IllegalStateException("Missing data/key.txt. Run from the repository root or restore the original key file.");
        }
        Cipher cipher;
        try {
            String[] stringKeys = keyContents.split("\\R");
            if (stringKeys.length < 2) {
                throw new IllegalArgumentException("Two cipher mappings are required.");
            }
            // The legacy key book can contain additional mappings; accounts use the first pair.
            // Retain the mapping direction used by existing credential files.
            cipher = new Cipher(new CipherKey(stringKeys[1] + "\n" + stringKeys[0]));
        } catch (IllegalArgumentException invalid) {
            throw new IllegalStateException("Invalid data/key.txt. Restore the original key before signing in.", invalid);
        }
        this.briefManager = new BriefManager(this.databaseURL);
        this.agentManager = new AgentManager(this.databaseURL);
        this.facilityManager = new FacilityManager(this.databaseURL);
        this.missionManager = new MissionManager(this.databaseURL);
        this.auditLogger = new AuditLogManager(this.databaseURL);
        this.userManager = new UserAccountManager(this.databaseURL, fileHandler, cipher);
    }


    ProgramControl(FileHandler fileHandler, BriefManager briefManager, AgentManager agentManager, FacilityManager facilityManager, AuditLogManager auditLogger, UserAccountManager userManager, MissionManager missionManager) {
        if (fileHandler == null || briefManager == null || agentManager == null || facilityManager == null || auditLogger == null || userManager == null) {
            throw new IllegalArgumentException("Dependencies cannot be null.");
        }

        this.fileHandler = fileHandler;
        this.briefManager = briefManager;
        this.agentManager = agentManager;
        this.facilityManager = facilityManager;
        this.auditLogger = auditLogger;
        this.userManager = userManager;
        this.missionManager = missionManager;
    }

    /**
     * Runs the main program, handles the creation of a database
     *
     * @param args Arguments to pasesed into ui.runInterface()
     */
    public void run(String[] args) 
    {
        // We are going to now create a table that contains for this
        // The database will now just be called "mission_database"
        // and it will contain a table for all mission information
        // Information in the database should be ciphered
        
        // Do not run the program, just display a help menu.
        if (args.length > 0 && args[0].equals("-h"))
        {
            String text = this.fileHandler.readFile("help.txt");
            System.out.println(text);
            return;
        }

        // Ensure that the file already exists, if not create it.
        if (!this.getAvailableFiles().contains(databaseFile))
        {
            fileHandler.writeFile(databaseFile, "");
        }

        // Then import the data from the relevant .tsv file as a .db
        this.createModelTables();
        this.loadTestData();

        // -web starts the authenticated web interface instead of the terminal menu
        if (LaunchOptions.isWebMode(args))
        {
            startWeb(WebServer.DEFAULT_PORT);
            return;
        }

        AgencyInterface ui =
            new AgencyInterface(this.agentManager, this.facilityManager, this.briefManager, this.userManager, this.missionManager,
                                this.auditLogger, new UserAccount("__DUMMY__", false), new Scanner(System.in), System.out);

        if (!authenticate(ui)) {
            return;
        }

        // --change-password changes the password right after login
        if (Arrays.asList(args).contains("--change-password"))
        {
            ui.changePasswordMenu();
        }

        ui.enableMessaging(new org.model.messaging.AuthenticatedMessageService(
                agentManager, new SqliteUserAccountStore(agentManager.getURL()),
                new org.model.messaging.SqliteMessageStore(agentManager.getURL()), ui.getCurrentUser()));
        WebServer managedServer = null;
        if (Arrays.asList(args).contains("-web-admin")) {
            managedServer = startWeb(WebServer.DEFAULT_PORT);
            if (managedServer == null) {
                return;
            }
            ui.enableSessionManagement(webSessions);
        }
        try {
            ui.run();
        } finally {
            if (managedServer != null) {
                managedServer.stop();
            }
        }
    }

    /** Bootstrap once, or authenticate the selected user; password setup stays in the terminal. */
    boolean authenticate(AgencyInterface ui) {
        try {
            if (!userManager.hasUsers()) {
                String[] data = ui.userCreationPrompt();
                ui.setUser(userManager.createFirstUser(data[0], data[1]));
                return true;
            }
            while (true) {
                String[] data = ui.userSelectionPrompt();
                if (data == null) {
                    return false;
                }
                String username = data[0];
                String password = data[1];
                if (userManager.getUser(username) != null && !userManager.passwordExists(username)
                        && !userManager.setInitialPassword(username, password)) {
                    ui.message("Unable to set the initial password. Try again or contact an administrator.");
                    continue;
                }
                UserAccount user = userManager.verifyLogin(username, password)
                        ? userManager.getUser(username) : null;
                if (user != null) {
                    ui.setUser(user);
                    auditLogger.log(user.getUsername(), "LOGIN", "LOGIN", "x");
                    return true;
                }
                ui.message("Invalid account information.");
                ui.message("Try again or enter empty username to exit.");
            }
        } catch (java.util.NoSuchElementException endOfInput) {
            return false;
        } catch (IllegalArgumentException | IllegalStateException unavailable) {
            ui.message("Unable to sign in: " + unavailable.getMessage());
            return false;
        }
    }

    // End of run()

    // Starts the web view on the port; returns null (with a message) when it cannot start,
    // for example before the first account has been created in the terminal.
    WebServer startWeb(int port)
    {
        // Do not initialize the web server or messaging without accounts.
        if (!userManager.hasUsers()) {
            System.out.println("Web view not started: No user accounts exist.");
            return null;
        }

        AppController controller = new AppController(briefManager, agentManager, missionManager, facilityManager, auditLogger);
        webSessions = new SessionManager(userManager);
        MessageWebHandler messaging = createMessageWebHandler();
        WebServer server = new WebServer(controller, userManager, webSessions, port, messaging);
        try
        {
            server.start();
        }
        catch (IllegalStateException | IOException e)
        {
            System.out.println("Web view not started: " + e.getMessage());
            return null;
        }
        System.out.println("Web view running at http://localhost:" + port + "/ (press Ctrl+C to stop)");
        return server;
    }

    /**
     * Helper: Creates the web messaging handler using the application's database.
     * Kept separate so web startup can be tested without real SQLite storage.
     */
    MessageWebHandler createMessageWebHandler() {
        return new MessageWebHandler(
                agentManager,
                new SqliteUserAccountStore(agentManager.getURL()),
                new org.model.messaging.SqliteMessageStore(agentManager.getURL())
        );
    }

    //@return list of available filenames
    public List<String> getAvailableFiles() {
        return fileHandler.getAvailableFiles();
    }

    /**
     * Reads and deciphers the selected file using the default key.
     *
     * The first line of key.txt is the original character mapping.
     * Using that same mapping as both lines creates the default
     * identity key.
     *
     * @param filename file to read
     * @return readable file contents, or null if the file cannot be read
     */
    public String getFileContents(String filename) {
        String keyContents = fileHandler.readFile("key.txt");

        if (keyContents == null) {
            return null;
        }

        String[] keyLines = keyContents.split("\\R");

        if (keyLines.length == 0) {
            return null;
        }

        String mapping = keyLines[0];

        return getFileContentsWithKey(filename, mapping + "\n" + mapping);
    }

    //Reads and deciphers the selected file using a particular key mapping from key.txt.
    //@param filename file to read
    //@param keyIndex index of the cipher mapping in key.txt
    // @return deciphered contents, or null if the file/key cannot be read
    public String getFileContents(String filename, int keyIndex) {
        String keyContents = fileHandler.readFile("key.txt");

        if (keyContents == null) {
            return null;
        }

        String[] keyLines = keyContents.split("\\R");

        if (keyLines.length == 0 ||
                keyIndex < 0 ||
                keyIndex >= keyLines.length) {
            throw new IllegalArgumentException("Invalid cipher key index.");
        }

        String mapping = keyLines[0];
        String cipherMapping = keyLines[keyIndex];

        return getFileContentsWithKey(
                filename,
                mapping + "\n" + cipherMapping
        );
    }

    // Reads a file and deciphers it using the supplied key.
    private String getFileContentsWithKey(String filename, String key) {
        String cipheredContents = fileHandler.readFile(filename);

        if (cipheredContents == null) {
            return null;
        }

        CipherKey cipherKey = new CipherKey(key);
        Cipher cipher = new Cipher(cipherKey);

        return cipher.decipher(cipheredContents);
    }

    // Creates model tables if they do not exist
    private void createModelTables()
    {
        briefManager.createTable();
        agentManager.createTable();
        facilityManager.createTable();
        missionManager.createTable();
    }

    // Loads the test data in data/*.tsv into any table that is still empty, so a fresh
    // database has records. Facilities go first because agents reference them.
    void loadTestData()
    {
        importIfEmpty(facilityManager, "data/facilities.tsv");
        importIfEmpty(agentManager, "data/agents.tsv");
        importIfEmpty(briefManager, "data/briefs.tsv");
    }

    private void importIfEmpty(IDatabaseManager<?> manager, String pathToTSV)
    {
        if (!manager.getRecords("id", "%").isEmpty()) return;
        try
        {
            manager.importTSV(pathToTSV, manager.getTableName(), "data", databaseFile);
        }
        catch (IOException | RuntimeException e)
        {
            System.out.println("Could not load test data from " + pathToTSV + ": " + e.getMessage());
        }
    }
}
