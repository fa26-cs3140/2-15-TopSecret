package org.view;

import java.io.IOException;
import java.io.PrintStream;
import java.util.Map;
import java.util.Arrays;
import java.util.stream.Collectors;
import java.util.ArrayList;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Scanner;
import java.util.function.Predicate;

import org.controller.AppController;
import org.controller.SessionManager;
import org.managers.RecordSearch;
import org.managers.RecordEditor;
import org.managers.SqliteRecordStore;
import org.controller.DebugHelper;
import org.managers.AgentManager;
import org.managers.BriefManager;
import org.managers.FacilityManager;
import org.managers.MissionManager;
import org.managers.UserAccountManager;
import org.managers.AuditLogService;
import org.model.*;
import org.model.Mission.MissionRuleId;

public class AgencyInterface {

    // private final AgencyDataService data;
    private final AgentManager aManager;
    private final FacilityManager fManager;
    private final BriefManager bManager;
    private final UserAccountManager uManager;
    private final MissionManager mManager;
    private final AuditLogService auditLog;
    private UserAccount currentUser;
    private final Scanner scanner;
    private final PrintStream output;
    private final AppController controller;

    private org.controller.messaging.MessageController messages;
    private SessionManager webSessions;

    private final String SEPARATOR = "-----------------";

    public AgencyInterface(AgentManager aManager, FacilityManager fManager, BriefManager bManager, UserAccountManager uManager, MissionManager mManager,
                           AuditLogService auditLog, UserAccount currentUser, Scanner scanner, PrintStream output) {
        this(aManager, fManager, bManager, uManager, mManager, auditLog, currentUser, scanner, output,
                new SqliteRecordStore(bManager == null ? null : bManager.getURL()));
    }

    AgencyInterface(AgentManager aManager, FacilityManager fManager, BriefManager bManager,
                    UserAccountManager uManager, MissionManager mManager, AuditLogService auditLog,
                    UserAccount currentUser, Scanner scanner, PrintStream output,
                    RecordEditor.Store<Object> changes) {
        if (aManager == null || fManager == null || bManager == null || uManager == null || auditLog == null || currentUser == null || scanner == null || output == null) {
            throw new IllegalArgumentException("Arguments cannot be null.");
        }
        // this.data = data;
        this.aManager = aManager;
        this.fManager = fManager;
        this.bManager = bManager;
        this.uManager = uManager;
        this.mManager = mManager;
        this.auditLog = auditLog;
        this.currentUser = currentUser;
        this.scanner = scanner;
        this.output = output;
        this.controller = new AppController(bManager, aManager, mManager, fManager, auditLog, changes);
    }

    public UserAccount getCurrentUser() {
        return currentUser;
    }

    public void run() {
        try {
            while (true) {
                displayMainMenu();
                switch (readLine()) {
                    case "1" -> runTypeMenu(RecordType.BRIEF);
                    case "2" -> runTypeMenu(RecordType.AGENT);
                    case "3" -> runTypeMenu(RecordType.FACILITY);
                    case "4" -> runTypeMenu(RecordType.MISSION);
                    case "5" -> { if (isAdmin()) userCreationMenu(); else invalidSelection(); }
                    case "6" -> { if (isAdmin()) displayAuditLog(); else invalidSelection(); }
                    case "7" -> { if (isAdmin()) userPromotionMenu(); else invalidSelection(); }
                    case "8" -> changePasswordMenu();
                    case "9" -> sendAgentMessage();
                    case "10" -> showMyMessages();
                    case "11" -> searchRecords();
                    case "12" -> manageWebSessions();
                    case "13" -> runTypeMenu(RecordType.COUNTRY);
                    case "0" -> { exit(); return; } // Make sure to run exit() to log logut info
                    default -> invalidSelection();
                }
            }
        } catch (NoSuchElementException e) {
            // Input ran out; stop quietly.
        } catch (IllegalStateException unavailable) {
            output.println("Agency storage is temporarily unavailable. Please sign in again later.");
        }
    }

    public void setUser(UserAccount user)
    {
        this.currentUser = user;
        this.messages = null; // Never retain a previous user's messaging session.
    }

    public void displayMainMenu() {
        output.println("\nTop Secret Main Menu\n1. Briefs\n2. Agents\n3. Facilities\n4. Missions");
        if (isAdmin()) {
            output.println("5. Create User");
            output.println("6. Review audit log");
            output.println("7. Manage User Permissions");
        }
        output.println("8. Change Password");
        if (messages != null) {
            try {
                long unread = messages.unreadCount();
                if (unread > 0) {
                    output.println("New messages: " + unread + " unread (option 10).");
                }
            } catch (IllegalArgumentException | IllegalStateException unavailable) {
                output.println("Message notifications temporarily unavailable.");
            }
        }
        if (messages != null) output.println("9. Send an agent message\n10. My messages");
        output.println("11. Search records");
        if (webSessions != null && isAdmin()) {
            output.println("12. Manage web sessions");
        }
        output.println("13. Countries");
        output.print("0. Exit\nSelect an option: ");
    }

    public void enableSessionManagement(SessionManager sessions) {
        webSessions = java.util.Objects.requireNonNull(sessions);
    }

    private void manageWebSessions() {
        if (webSessions == null) {
            invalidSelection();
            return;
        }
        try {
            while (true) {
                UserAccount actor = uManager.getUser(currentUser.getUsername());
                List<SessionManager.SessionSummary> sessions = webSessions.listSessions(actor);
                output.println("Username | Token | Last activity (UTC)");
                for (SessionManager.SessionSummary session : sessions) {
                    output.println(session.username() + " | " + session.token() + " | " + session.lastActivity());
                }
                String token = prompt("Token to revoke, r to refresh, or Enter to return: ");
                if (token.isBlank()) {
                    return;
                }
                if (!token.equals("r")) {
                    webSessions.revokeSession(uManager.getUser(currentUser.getUsername()), token);
                    output.println("Session revoked.");
                }
            }
        } catch (SecurityException denied) {
            output.println(denied.getMessage());
        }
    }

    private void searchRecords() {
        String query = prompt("Search text: ");
        List<RecordSearch.Match> matches = new RecordSearch(bManager, aManager, fManager, mManager).find(query);
        if (matches.isEmpty()) {
            output.println("No matching records.");
        }
        for (RecordSearch.Match match : matches) {
            output.println(match.type().getSingular() + " " + match.id() + ". " + match.title());
        }
    }

    public void displayTypeMenu(RecordType type) {
        output.println("\n" + type.getTitle() + "\n1. List\n2. Read");
        if (isAdmin()) {
            output.println("3. Add");
            // Cannot import missions
            if (type != RecordType.MISSION && type != RecordType.COUNTRY) output.println("4. Import");
            if (type == RecordType.MISSION) output.println("4. Toggle Active Status");
            output.println("5. Edit");
        }
        output.print("0. Back\nSelect an option: ");
    }

    /** Called by ProgramControl only after successful login/account bootstrap. */
    public void enableMessaging(org.model.messaging.MessageService service) {
        messages = new org.controller.messaging.MessageController(service,
                new org.view.messaging.TerminalMessageView(output));
    }

    private void sendAgentMessage() {
        if (messages == null) { invalidSelection(); return; }
        try {
            messages.listAgents();
            Integer id = readId("Agent ID: ");
            if (id == null) return;
            output.println("Write your message. A line containing . sends; /cancel cancels.");
            StringBuilder body = new StringBuilder();
            while (true) {
                if (!scanner.hasNextLine()) return; // EOF never sends a partial message.
                String line = scanner.nextLine();
                if (line.equals("/cancel")) { output.println("Message cancelled."); return; }
                if (line.equals(".")) break;
                if (!body.isEmpty()) body.append("\n");
                body.append(line);
            }
            messages.sendMessage(id, body.toString());
        } catch (IllegalStateException e) {
            output.println("Messaging unavailable. No delivery was confirmed.");
        }
    }


    private void showMyMessages() {
        if (messages == null) {
            invalidSelection();
            return;
        }

        try {
            // Display the inbox without marking messages as read
            List<org.model.messaging.Message> inbox = messages.showInbox();

            if (inbox.isEmpty()) {
                return;
            }

            output.print("Enter message number (0 to return): ");

            String input = readLine();

            int selection;

            try {
                selection = Integer.parseInt(input);
            } catch (NumberFormatException e) {
                output.println("Invalid message number.");
                return;
            }

            if (selection == 0) {
                return;
            }

            if (selection < 1 || selection > inbox.size()) {
                output.println("Invalid message number.");
                return;
            }

            // Convert the displayed list number into the actual message ID.
            long messageId = inbox.get(selection - 1).getId();

            // Opening the message marks it as read in SQLite.
            messages.readMessage(messageId);

        } catch (IllegalStateException | IllegalArgumentException e) {
            output.println("Inbox unavailable. Please contact an administrator.");
        }
    }

    public String[] userCreationPrompt()
    {
        output.println(this.SEPARATOR);
        output.println("User Creation Menu");
        String username = promptUntilValid("Username: ", uManager::isValidUsername,
                "Usernames need 3+ letters, numbers, hyphens, or underscores.");
        String password = promptNewPassword();
        output.println(this.SEPARATOR);

        return new String[] { username, password };
    }

    // Asks for the current password before saving a new one. Returns true if the password changed.
    public boolean changePasswordMenu()
    {
        output.println(this.SEPARATOR);
        output.print("Current password: ");
        if (!uManager.verifyLogin(currentUser.getUsername(), scanner.nextLine()))
        {
            output.println("Incorrect password. Password not changed.");
            output.println(this.SEPARATOR);
            return false;
        }
        boolean changed = uManager.changePassword(currentUser.getUsername(), promptNewPassword());
        output.println(changed ? "Password changed." : "Unable to change password.");
        output.println(this.SEPARATOR);
        return changed;
    }

    private String promptNewPassword()
    {
        while (true) {
            output.print("Password: ");
            String password = scanner.nextLine();
            if (uManager.isValidPassword(password)) {
                return password;
            }
            output.println("Passwords need 5+ characters with uppercase and lowercase letters.");
        }
    }

    private String promptUntilValid(String label, Predicate<String> isValid, String rules)
    {
        while (true)
        {
            String value = prompt(label);
            if (isValid.test(value)) return value;
            output.println(rules);
        }
    }

    private void exit()
    {
        try {
            auditLog.log(currentUser.getUsername(), "LOGOUT", "LOGOUT", "x");
        } catch (IllegalStateException unavailable) {
            output.println("Unable to record logout: audit storage is unavailable.");
        }
        output.println("Exiting Top Secret.");
    }

    private void userCreationMenu()
    {
        output.println(this.SEPARATOR);
        output.println("Create new user account");
        String username = promptUntilValid("Username: ", uManager::isValidUsername,
                "Usernames need 3+ letters, numbers, hyphens, or underscores.");
        // Reload permissions after input, in case another administrator demoted us.
        if (!isAdmin()) {
            output.println("Access denied. Only administrators can create users.");
            return;
        }
        try
        {
            uManager.createUser(username, false);
        }
        catch (IllegalArgumentException | IllegalStateException e)
        {
            output.println("Unable to create user: " + e.getMessage());
            output.println(this.SEPARATOR);
            return;
        }
        output.println("User created. They must choose their password at their first terminal login.");
        try {
            auditLog.log(currentUser.getUsername(), "CREATE", "USER", username);
        } catch (IllegalStateException unavailable) {
            output.println("User created, but audit recording is temporarily unavailable.");
        }
        output.println(this.SEPARATOR);
    }

    private void userPromotionMenu()
    {
        output.println(this.SEPARATOR);
        output.println("Grant or revoke administrative privelages");
        output.println(this.SEPARATOR);
        List<UserAccount> users = uManager.getUsers();
        int i = 0;
        for (UserAccount user : users)
        {
            i++;
            output.println("%d. %s".formatted(i, user.getUsername()));
        }
        Boolean inMenu = true;
        UserAccount selectedUser = null;
        while (inMenu)
        {
            output.println(this.SEPARATOR);
            output.print("Select username (Bank to exit): ");
            String username = readLine();
            if (username.isBlank()) return;
            selectedUser = uManager.getUser(username);
            // If cannot find the user
            if (selectedUser == null)
            {
                output.println("User not found.");
            }
            // If user tries to promote/demote themselves
            else if (selectedUser.getUsername().equals(currentUser.getUsername()))
            {
                output.println("User cannot be yourself.");
            }
            else
            {
                // Username is valid, we can go on
                inMenu = false;
            }
        }
        output.println(this.SEPARATOR);
        output.println("0. Exit\n1. Promote to Admin\n2. Demote to Standard User");
        inMenu = true;
        int option = 0;
        while (inMenu)
        {
            try
            {
                output.print("Select option: ");
                option = Integer.parseInt(readLine());
                if (option != 0 && option != 1 && option != 2) throw new NumberFormatException();
                // If everything works, we can leave
                inMenu = false;

            } catch (NumberFormatException e)
            {
                output.println("Invalid selection. Try again");
            }
        }
        output.println(this.SEPARATOR);
        if (option == 0) return; // Exit code means to leave
        if (!isAdmin()) {
            output.println("Access denied. Only administrators can manage permissions.");
            return;
        }
        boolean grantAdmin = option == 1;
        if (selectedUser.isAdmin() == grantAdmin) {
            output.println(grantAdmin ? "User is already an admin." : "User is already a standard user.");
            return;
        }
        try {
            if (!uManager.setUserAdmin(selectedUser.getUsername(), grantAdmin)) {
                output.println("Unable to update permissions. Refresh the account and try again.");
                return;
            }
        } catch (IllegalArgumentException | IllegalStateException unavailable) {
            output.println("Unable to update permissions: " + unavailable.getMessage());
            return;
        }
        selectedUser.setAdmin(grantAdmin);
        output.println((grantAdmin ? "Promoted " : "Demoted ") + selectedUser.getUsername());
        try {
            auditLog.log(currentUser.getUsername(), "ACCOUNT", grantAdmin ? "PROMOTION" : "DEMOTION",
                    selectedUser.getUsername());
        } catch (IllegalStateException unavailable) {
            output.println("Permissions updated, but audit recording is temporarily unavailable.");
        }
    }

    public String[] userSelectionPrompt()
    {
        output.println(this.SEPARATOR);
        output.println("Login Menu");
        output.print("Username: ");
        String username = readLine();
        // Return null if no username to signal ending the program
        if (username.isBlank()) return null;
        String password;
        if (uManager.getUser(username) != null && !uManager.passwordExists(username)) {
            output.println("First login: choose your own password.");
            password = promptNewPassword();
        } else {
            output.print("Password: ");
            password = scanner.nextLine();
        }
        output.println(this.SEPARATOR);

        return new String[] { username, password };
    }

    public void message(String message)
    {
        output.println(message);
    }

    private void runTypeMenu(RecordType type) {
        // Can only create missions if there exists at least one facility
        if (type == RecordType.MISSION && fManager.getRecords("id", "%").isEmpty())
        {
            output.println("Cannot create a mission: No available facilities.");
            return;
        }
        while (true) {
            displayTypeMenu(type);
            switch (readLine()) {
                case "1" -> listRecords(type);
                case "2" -> readRecord(type);
                case "3" -> { if (isAdmin()) addRecord(type); else invalidSelection(); }
                case "4" -> { 
                                if (isAdmin() && type != RecordType.MISSION && type != RecordType.COUNTRY) importRecords(type);
                                else if (isAdmin() && type == RecordType.MISSION) missionToggleActive();
                                else invalidSelection(); 
                            }
                case "5" -> { if (isAdmin()) editRecord(type); else invalidSelection(); }
                case "0" -> { return; }
                default -> invalidSelection();
            }
        }
    }

    private void editRecord(RecordType type) {
        Integer id = readId("Record ID to edit: ");
        if (id == null) {
            return;
        }
        Map<String, String> current = controller.formValues(type, id);
        if (current == null) {
            output.println("Record not found.");
            return;
        }
        output.println(controller.readRecord(type, id, currentUser));
        output.println("Blank keeps the current value; /clear empties a field; /cancel cancels the edit.");
        Map<String, String> edited = new java.util.LinkedHashMap<>(current);
        for (FormField field : org.controller.RecordForms.fieldsFor(type)) {
            String choices = field.options().isEmpty() ? "" : " choices: "
                    + (field.optionLabels().isEmpty() ? field.options() : field.optionLabels());
            output.print(field.label() + " [" + current.getOrDefault(field.name(), "") + "]" + choices + ": ");
            String value = scanner.nextLine();
            if (value.equalsIgnoreCase("/cancel")) {
                output.println("Edit cancelled.");
                return;
            }
            if (value.equalsIgnoreCase("/clear")) {
                edited.put(field.name(), "");
            } else if (!value.isEmpty()) {
                edited.put(field.name(), value);
            }
        }
        try {
            controller.updateRecord(type, id, edited, uManager.getUser(currentUser.getUsername()));
            output.println("Record updated.");
        } catch (IllegalArgumentException | IllegalStateException | SecurityException failure) {
            output.println("Unable to edit: " + failure.getMessage());
        }
    }

    // Helper function to toggle mission activity
    private boolean missionToggleActive()
    {
        output.println(this.SEPARATOR);
        if (mManager.getRecords("id", "%").isEmpty())
        {
            output.println("No available missions.");
            return false;
        }
        boolean validSelection = false;
        List<Mission> ms = new ArrayList<>();
        while (!validSelection)
        {
            String response = prompt("Select mission id to toggle: ");
            if (response.isBlank()) return false; // Just exit if empty
            try
            {
                int id = Integer.parseInt(response);
                ms = mManager.getRecords("id", String.valueOf(id)); // should always be size one bc id is a primary key

                if (ms != null && ms.size() != 0) validSelection = true;
                else {
                    output.println("Invalid mission selected. Try again.");
                    output.println(this.SEPARATOR);
                }

            } catch (NumberFormatException e) {
                output.println("Invalid input, try again.");
                output.println(this.SEPARATOR);
            }
        }

        // By this point we can be certain there is at least 1 mission in ms
        Mission m = ms.get(0);
        if (!Boolean.TRUE.equals(mManager.updateRecord("id", String.valueOf(m.getId()),
                "active", String.valueOf(m.isActive() ? 0 : 1)))) {
            output.println("Unable to change mission status. Refresh the mission and try again.");
            return false;
        }
        String activeStatus = !m.isActive() ? "TRUE" : "FALSE"; // checks inverse
        output.println("Set active status of mission \"%s\" to %s".formatted(m.getTitle(), activeStatus));
        return true; // Successful operation
    }

    // List, read and audit-log text comes from AppController, which the web view also uses.
    private void listRecords(RecordType type) {
        output.println(this.SEPARATOR);
        output.println(controller.listRecords(type));
        output.println(this.SEPARATOR);
    }

    private void readRecord(RecordType type) {
        output.println(this.SEPARATOR);
        Integer id = readId("Enter " + type.getSingular() + " ID: ");
        if (id == null) {
            return;
        }
        output.println(controller.readRecord(type, id, currentUser));

        if (type == RecordType.MISSION && controller.formValues(type, id) != null && isAdmin()) {
            output.println("1. Add a brief to this mission\n0. Back");
            if (readLine().equals("1")) {
                try {
                    int added = controller.createMissionBrief(id, Map.of("title", prompt("Title: "),
                            "date", prompt("Date (yyyy-mm-dd): "), "text", prompt("Text: ")),
                            uManager.getUser(currentUser.getUsername()));
                    output.println("Added brief " + added + " to mission " + id + ".");
                } catch (IllegalArgumentException | IllegalStateException | SecurityException failure) {
                    output.println("Unable to add mission brief: " + failure.getMessage());
                }
            }
        }
        output.println(this.SEPARATOR);
    }

    private void addRecord(RecordType type) {
        output.println(this.SEPARATOR);
        try {
            Integer id = switch (type) {
                case BRIEF -> createRecord(type, Map.of("title", prompt("Title: "),
                        "date", prompt("Date (yyyy-mm-dd): "), "text", prompt("Text: ")));
                case AGENT -> addAgent();
                case COUNTRY -> createRecord(type, Map.of("name", prompt("Name: ")));
                case FACILITY -> addFacility();
                case MISSION -> addMission();
            };
            if (id != null) {
                output.println("Added " + type.getSingular() + " with ID " + id + ".");
            }
        } catch (IllegalArgumentException | IllegalStateException | SecurityException e) {
            output.println("Unable to add " + type.getSingular() + ": " + e.getMessage());
        }
        output.println(this.SEPARATOR);
    }

    private Integer addFacility() {
        String name = prompt("Name: ");
        String abbreviation = prompt("Abbreviation: ");
        int countryId = promptCountry("Country (name or ID, Exit to cancel): ");
        if (countryId < 0) {
            return null;
        }
        return createRecord(RecordType.FACILITY, Map.of("name", name, "abbreviation", abbreviation,
                "countryId", String.valueOf(countryId)));
    }

    private int promptCountry(String label) {
        while (true) {
            String input = prompt(label);
            if (input.equalsIgnoreCase("exit")) {
                return -1;
            }
            Country country;
            try {
                country = fManager.getCountry(Integer.parseInt(input));
            } catch (NumberFormatException nameInput) {
                country = fManager.getCountry(input);
            }
            if (country != null) {
                return country.getID();
            }
            output.println("Country not found. Try again or type Exit to cancel.");
        }
    }

    private Boolean importRecords(RecordType type)
    {
        // TODO: Log imports. Rewrite aManager to allow for dynamic parameters (only first two are
        // guarenteed not null)
        output.println(this.SEPARATOR);
        output.print("Input path to file: ");
        String pathToTSV = readLine();
        int recordsAdded = 0;
        try {
            recordsAdded = controller.importRecords(type, java.nio.file.Path.of(pathToTSV),
                    uManager.getUser(currentUser.getUsername()));
        } catch (IllegalArgumentException e) {
            output.println("Unable to import TSV file.");
        } catch (IOException e) {
            output.println("Unable to find " + pathToTSV);
        } catch (Exception e) {
            output.println("Something went wrong.");
        }

        if (type == RecordType.MISSION)
        {
            output.println("Cannot import a mission file.");
            return false;
        }

        if (recordsAdded == 0) { output.println("Unable to import TSV file."); }
        else { output.println("TSV Successfully imported!"); }


        return recordsAdded > 0;
    }


    private Integer addAgent() {
        String name = prompt("Name: ");
        String born = prompt("Date of birth (yyyy-mm-dd): ");
        String died = prompt("Date of death (yyyy-mm-dd, blank if none): ");
        String notes = prompt("Notes (blank if none): ");
        Integer facilityId = readId("Facility ID: ");
        if (facilityId == null) {
            return null;
        }
        String status = prompt("Status (" + String.join(", ", AgentStatus.labels())
                + "; blank for Dead with a date of death, otherwise Active): ");
        if (status.isBlank()) {
            status = AgentStatus.defaultFor(died.isBlank() ? null : died).getLabel();
        }
        return createRecord(RecordType.AGENT, Map.of("name", name,
                "dateOfBirth", born, "dateOfDeath", died, "notes", notes,
                "facilityId", String.valueOf(facilityId), "status", status));
    }

    private Integer addMission() {
        // Missions are created by default active. Must be set inactive manually after creation
        String title = prompt("Title: ");
        // Get list of Briefs
        String[] briefNames = prompt("Brief titles, comma separated: ").split(",");
        for (int i = 0; i < briefNames.length; i++) briefNames[i] = briefNames[i].trim();
        List<Brief> briefRecs = new ArrayList<>();
        for (int i = 0; i < briefNames.length; i++)
        {
            List<Brief> briefsToAdd = bManager.getRecords(bManager.getColumnNames()[1], briefNames[i]);
            briefRecs.addAll(briefsToAdd);
        }
        int[] briefIds = new int[briefRecs.size()];
        for (int i = 0; i < briefIds.length; i++)
        {
            briefIds[i] = briefRecs.get(i).getId();
        }

        // Get list of Agents
        String[] agentNames = prompt("Agent names, comma separated: ").split(",");
        for (int i = 0; i < agentNames.length; i++) agentNames[i] = agentNames[i].trim();
        for (int i = 0; i < agentNames.length; i++)
        {
            DebugHelper.debugPrintln("Agent Names: " + agentNames[i]);
        }
        List<Agent> agentRecs = new ArrayList<>();
        for (int i = 0; i < agentNames.length; i++)
        {
            List<Agent> agentsToAdd = aManager.getRecords(aManager.getColumnNames()[1], agentNames[i]);
            agentRecs.addAll(agentsToAdd);
        }
        int[] agentIds = new int[agentRecs.size()];
        for (int i = 0; i < agentIds.length; i++)
        {
            agentIds[i] = agentRecs.get(i).getId();
        }

        String facilityName = prompt("Facility name: ");
        List<Facility> matchingFacilities = fManager.getRecords(fManager.getColumnNames()[1], facilityName);
        if (matchingFacilities.isEmpty()) {
            throw new IllegalArgumentException("No facility found with that name.");
        }
        int facilityId = matchingFacilities.getFirst().getId();

        int ruleId = 0;
        boolean ruleIdValid = false;
        while (!ruleIdValid)
        {
            try {
                output.println("Select rule type (by #):");
                // Mission rules start from 1, so normalise accordingly
                for (int i = 0; i < MissionRuleId.IDS.length; i++)
                {
                    output.println("%d. %s".formatted(i + 1, MissionRuleId.getRuleName(i + 1)));
                }
                ruleId = Integer.parseInt(prompt("Select: "));
                DebugHelper.debugPrintln("Rule id found: " + MissionRuleId.getRuleName(ruleId));
                if (MissionRuleId.validateID(ruleId)) ruleIdValid = true;
                else throw new IllegalArgumentException();
            } catch (NumberFormatException e) {
                output.println("Invalid selection, try again.");
            } catch (IllegalArgumentException e ) {
                output.println("Rule not found, try again.");
            }
        }

        return createRecord(RecordType.MISSION, Map.of("title", title, "facilityId", String.valueOf(facilityId),
                "briefIds", Arrays.stream(briefIds).mapToObj(String::valueOf).collect(Collectors.joining(",")),
                "agentIds", Arrays.stream(agentIds).mapToObj(String::valueOf).collect(Collectors.joining(",")),
                "ruleId", String.valueOf(ruleId), "active", String.valueOf(true)
                ));
    }

    private int createRecord(RecordType type, Map<String, String> values) {
        UserAccount actor = uManager.getUser(currentUser.getUsername());
        return controller.createRecord(type, values, actor);
    }

    private void displayAuditLog() {
        output.println(this.SEPARATOR);
        output.println(controller.auditLog(currentUser));
        output.println(this.SEPARATOR);
    }

    private boolean isAdmin() {
        UserAccount account = uManager == null ? null : uManager.getUser(currentUser.getUsername());
        return account != null && account.isAdmin();
    }

    private String readLine() {
        return scanner.nextLine().trim();
    }

    private String prompt(String label) {
        output.print(label);
        return readLine();
    }

    private Integer readId(String label) {
        try {
            return Integer.parseInt(prompt(label));
        } catch (NumberFormatException e) {
            output.println("Invalid ID.");
            return null;
        }
    }

    private void invalidSelection() {
        output.println("Invalid selection. Please try again.");
    }

}
