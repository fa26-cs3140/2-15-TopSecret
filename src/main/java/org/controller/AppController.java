package org.controller;

import org.managers.AgentManager;
import org.managers.AuditLogService;
import org.managers.BriefManager;
import org.managers.FacilityManager;
import org.managers.RecordRelationships;
import org.model.RelatedRecord;
import org.managers.RecordEditor;
import org.managers.SqliteRecordStore;
import org.managers.MissionManager;
import org.model.Agent;
import org.model.AgentStatus;
import org.model.AuditLogEntry;
import org.model.Brief;
import org.model.Country;
import org.model.Facility;
import org.model.Mission;
import org.model.MissionHistoryEntry;
import org.model.RecordType;
import org.model.UserAccount;
import org.model.Mission.MissionRuleId;
import org.view.FormField;

import java.time.Clock;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Comparator;

// Control logic shared by the terminal and web interfaces.
// Read methods return plain text; the terminal prints it and the web view wraps it in HTML.
// Create/update methods take form values keyed by RecordForms field names.
public class AppController {

    // Starts the agent detail line that lists the agent's missions; the web page shows them as links instead.
    public static final String HISTORY_LABEL = "Mission history: ";

    private final BriefManager briefManager;
    private final AgentManager agentManager;
    private final MissionManager missionManager;
    private final FacilityManager facilityManager;
    private final AuditLogService auditLog;
    private final RecordEditor.Store<Object> changes;

    public AppController(BriefManager briefManager, AgentManager agentManager, MissionManager missionManager,
                         FacilityManager facilityManager, AuditLogService auditLog) {
        this(briefManager, agentManager, missionManager, facilityManager, auditLog,
                new SqliteRecordStore(briefManager == null ? null : briefManager.getURL()));
    }

    public AppController(BriefManager briefManager, AgentManager agentManager, MissionManager missionManager,
                         FacilityManager facilityManager, AuditLogService auditLog,
                         RecordEditor.Store<Object> changes) {
        if (briefManager == null || agentManager == null || missionManager == null || facilityManager == null
                || auditLog == null) {
            throw new IllegalArgumentException("Arguments cannot be null.");
        }
        this.briefManager = briefManager;
        this.agentManager = agentManager;
        this.missionManager = missionManager;
        this.facilityManager = facilityManager;
        this.auditLog = auditLog;
        this.changes = java.util.Objects.requireNonNull(changes);
    }

    // One line per record ("id. name"), or a "No ... are available." message.
    public String listRecords(RecordType type) {
        List<String> lines = switch (type) {
            case BRIEF -> briefManager.getRecords("id", "%").stream()
                    .map(b -> b.getId() + ". " + b.getTitle()).toList();
            case AGENT -> agentManager.getRecords("id", "%").stream()
                    .map(a -> a.getId() + ". " + a.getName()).toList();
            case COUNTRY -> facilityManager.getCountries().stream()
                    .map(country -> country.getID() + ". " + country.getName()).toList();
            case FACILITY -> facilityManager.getRecords("id", "%").stream()
                    .map(f -> f.getId() + ". " + f.getName() + " (" + f.getAbbreviation() + ")"
                            + countryName(f.getCountryID()).map(name -> " [" + name + "]").orElse("")).toList();
            case MISSION -> missionManager.getRecords("id", "%").stream()
                    .map(m -> m.getId() + ". " + m.getTitle()).toList();
        };
        if (lines.isEmpty()) {
            return "No " + type.getTitle().toLowerCase() + " are available.";
        }
        return String.join("\n", lines);
    }

    // Record details, one property per line. Records a READ audit entry when found.
    public String readRecord(RecordType type, int id, UserAccount user) {
        Optional<List<String>> details = switch (type) {
            case BRIEF -> brief(id).map(b -> List.of("Title: " + b.getTitle(), "Date: " + b.getDate(),
                    "Text: " + b.getText()));
            case AGENT -> agent(id).map(a -> List.of("Name: " + a.getName(), "Date of birth: " + a.getDateOfBirth(),
                    "Date of death: " + orNA(a.getDateOfDeath()), "Notes: " + orNA(a.getNotes()),
                    "Facility ID: " + a.getFacilityId(), "Status: " + a.getStatus().getLabel(),
                    HISTORY_LABEL + historyLine(missionHistory(id))));
            case FACILITY -> facility(id).map(f -> List.of("Name: " + f.getName(),
                    "Abbreviation: " + f.getAbbreviation(),
                    "Country: " + countryName(f.getCountryID()).orElse("N/A")));
            case COUNTRY -> countryName(id).map(name -> List.of("Name: " + name));
            case MISSION -> mission(id).map(m -> List.of("Title: " + m.getTitle(),
                    "Brief Ids: " + m.getBriefIdsAsString(), "Agent Ids: " + m.getAgentIdsAsString(),
                    "Facility Id: " + m.getFacilityId(), "Mission Rule: " + MissionRuleId.getRuleName(m.getMissionRule()), 
                    "Active: " + String.valueOf(m.isActive())));
        };
        if (details.isEmpty()) {
            return "No " + type.getSingular() + " found with ID " + id + ".";
        }
        auditLog.log(user.getUsername(), "READ", type.name(), String.valueOf(id));
        return String.join("\n", details.get());
    }

    public Optional<List<Brief>> missionBriefsForDownload(int missionId, UserAccount user) {
        if (user == null) {
            throw new SecurityException("Login is required to download mission briefs.");
        }

        if (mission(missionId).isEmpty()) {
            return Optional.empty();
        }

        List<Brief> briefs = briefManager.getMissionBriefs(missionId);

        auditLog.log(user.getUsername(), "READ", "MISSION", String.valueOf(missionId));

        for (Brief brief : briefs) {
            auditLog.log(user.getUsername(), "READ", "BRIEF", String.valueOf(brief.getId()));
        }

        return Optional.of(briefs);
    }

    public List<RelatedRecord> relatedRecords(RecordType type, int id) {
        return new RecordRelationships(briefManager, agentManager, facilityManager, missionManager).find(type, id);
    }

    // Every mission the agent has been assigned to, current and past.
    public List<MissionHistoryEntry> missionHistory(int agentId) {
        return agentManager.getMissionHistory(agentId);
    }

    // "Recon (past), Sandtrap (current)", or "None" for an agent who has never been assigned.
    private static String historyLine(List<MissionHistoryEntry> history) {
        if (history.isEmpty()) {
            return "None";
        }
        return String.join(", ", history.stream()
                .map(entry -> entry.title() + (entry.current() ? " (current)" : " (past)")).toList());
    }

    // One line per audit entry for admins; an access-denied message for everyone else.
    public String auditLog(UserAccount user) {
        if (!user.isAdmin()) {
            return "Access denied. Only administrators can review the audit log.";
        }

        return formatAuditEntries(auditLog.getAuditLog(), "No audit entries have been recorded.");
    }

    // Overloaded method for feature e in HW8
    // To avoid SQL injections, we handle the filtering using Java instead of SQL
    // This is slightly inefficient and could definitely be improved later on
    public String auditLog(UserAccount user, String username, boolean descending) {
        if (!user.isAdmin()) {
            return "Access denied. Only administrators can review the audit log.";
        }

        List<AuditLogEntry> entries = auditLog.getAuditLog();

        if (entries == null || entries.isEmpty()) {
            return "No audit entries have been recorded.";
        }

        Comparator<AuditLogEntry> order = Comparator.comparing(AuditLogEntry::getTimestamp).thenComparingInt(AuditLogEntry::getId);

        if (descending) {
            order = order.reversed();
        }

        List<AuditLogEntry> matching = entries
                .stream()
                .filter(entry -> username == null || username.isBlank() || username.equals(entry.getUsername()))
                .sorted(order)
                .toList();

        return formatAuditEntries(matching, "No audit entries match the selected user.");
    }

    // Helper method due to redundant usage
    private static String formatAuditEntries(List<AuditLogEntry> entries, String emptyMessage) {
        if (entries == null || entries.isEmpty()) {
            return emptyMessage;
        }

        return String.join("\n", entries.stream()
                .map(e -> e.getTimestamp() + " | "
                        + e.getUsername() + " | "
                        + e.getAction() + " | "
                        + e.getContentType() + " "
                        + e.getContentIdentifier())
                .toList());
    }

    // Only administrators may create or edit records.
    public boolean canEdit(UserAccount user) {
        return user != null && user.isAdmin();
    }

    // Current values of a record keyed by RecordForms field name, used to fill the edit form.
    // Returns null when no record has that ID. Missing optional values are empty strings.
    public Map<String, String> formValues(RecordType type, int id) {
        Optional<Map<String, String>> values = switch (type) {
            case BRIEF -> brief(id).map(b -> values("title", b.getTitle(), "date", b.getDate(), "text", b.getText()));
            case AGENT -> agent(id).map(a -> values("name", a.getName(), "dateOfBirth", a.getDateOfBirth(),
                    "dateOfDeath", a.getDateOfDeath(), "notes", a.getNotes(),
                    "facilityId", String.valueOf(a.getFacilityId()), "status", a.getStatus().getLabel()));
            case FACILITY -> facility(id).map(f -> values("name", f.getName(), "abbreviation", f.getAbbreviation(),
                    "countryId", String.valueOf(f.getCountryID())));
            case COUNTRY -> countryName(id).map(name -> values("name", name));
            case MISSION -> mission(id).map(m -> values("title", m.getTitle(),
                    "facilityId", String.valueOf(m.getFacilityId()),
                    "briefIds", joinIds(m.getBriefIds()), "agentIds", joinIds(m.getAgentIds()), 
                    "ruleId", String.valueOf(m.getMissionRule()),
                    "active", String.valueOf(m.isActive())));
        };
        return values.orElse(null);
    }

    // Creates a record from submitted form values, logs CREATE, and returns the new record's ID.
    // Throws SecurityException for non-admins and IllegalArgumentException for invalid values.
    public int createRecord(RecordType type, Map<String, String> values, UserAccount user) {
        requireEditor(user);
        Map<String, String> v = cleaned(type, values);
        Object record = model(type, 1, v);
        return editor(type).create(user, record);
    }

    /** Creates a new brief in the referring mission without replacing other assignments. */
    public int createMissionBrief(int missionId, Map<String, String> values, UserAccount user) {
        requireEditor(user);
        if (missionId <= 0 || mission(missionId).isEmpty()) {
            throw new IllegalArgumentException("The referring mission no longer exists.");
        }
        Object brief = model(RecordType.BRIEF, 1, cleaned(RecordType.BRIEF, values));
        return editor(RecordType.BRIEF).createLinkedBrief(user, brief, missionId);
    }

    public void updateRecord(RecordType type, int id, Map<String, String> values, UserAccount user) {
        requireEditor(user);
        if (formValues(type, id) == null) {
            throw new IllegalArgumentException("No " + type.getSingular() + " found with ID " + id + ".");
        }
        Object record = model(type, id, cleaned(type, values));
        if (!editor(type).update(user, record)) {
            throw new IllegalArgumentException("The record no longer exists.");
        }
    }

    public int importRecords(RecordType type, java.nio.file.Path path, UserAccount user)
            throws java.io.IOException {
        requireEditor(user);
        List<Object> records = new org.managers.RecordImport().read(type, path);
        return editor(type).importRecords(user, records).size();
    }

    private RecordEditor<Object> editor(RecordType type) {
        return new RecordEditor<>(type, changes, record -> switch (record) {
            case Brief brief -> brief.getId();
            case Agent agent -> agent.getId();
            case Facility facility -> facility.getId();
            case Country country -> country.getID();
            case Mission mission -> mission.getId();
            default -> throw new IllegalArgumentException("Unsupported content record.");
        }, Clock.systemUTC());
    }

    private Object model(RecordType type, int id, Map<String, String> values) {
        return switch (type) {
            case BRIEF -> new Brief(id, values.get("title"), values.get("date"), values.get("text"), null);
            case AGENT -> new Agent(id, values.get("name"), values.get("dateOfBirth"),
                    values.get("dateOfDeath"), values.get("notes"), facilityId(values),
                    AgentStatus.fromLabel(values.get("status")));
            case FACILITY -> new Facility(id, values.get("name"), values.get("abbreviation"), countryId(values));
            case COUNTRY -> new Country(values.get("name"), id, new Facility[0]);
            case MISSION -> new Mission(id, values.get("title"), briefIds(values), agentIds(values), facilityId(values), ruleId(values), active(values));
        };
    }

    private void requireEditor(UserAccount user) {
        if (!canEdit(user)) {
            throw new SecurityException("Access denied. Only administrators can create or edit records.");
        }
    }

    // ---- lookups ----

    private Optional<Brief> brief(int id) {
        return briefManager.getRecords("id", "%").stream().filter(b -> b.getId() == id).findFirst();
    }

    private Optional<Agent> agent(int id) {
        return agentManager.getRecords("id", "%").stream().filter(a -> a.getId() == id).findFirst();
    }

    private Optional<Facility> facility(int id) {
        return facilityManager.getRecords("id", "%").stream().filter(f -> f.getId() == id).findFirst();
    }

    private Optional<Mission> mission(int id) {
        return missionManager.getRecords("id", "%").stream().filter(m -> m.getId() == id).findFirst();
    }

    // ---- form value helpers ----

    // Trimmed values for the type's fields, blanks as null. Throws when a required field is blank.
    private static Map<String, String> cleaned(RecordType type, Map<String, String> values) {
        Map<String, String> cleaned = new LinkedHashMap<>();
        for (FormField field : RecordForms.fieldsFor(type)) {
            String raw = values == null ? null : values.get(field.name());
            String value = raw == null || raw.isBlank() ? null : raw;
            if (value == null && field.required()) {
                throw new IllegalArgumentException(field.label() + " is required.");
            }
            if (value != null && field.kind() != FormField.Kind.TEXTAREA) {
                value = value.trim();
            }
            cleaned.put(field.name(), value);
        }
        return cleaned;
    }

    private boolean active(Map<String, String> v) {
        String value = v.get("active");
        if ("true".equalsIgnoreCase(value) || "1".equals(value)) {
            return true;
        }
        if ("false".equalsIgnoreCase(value) || "0".equals(value)) {
            return false;
        }
        throw new IllegalArgumentException("Mission status must be Active or Inactive.");
    }

    // Rule ID from the form
    private int ruleId(Map<String, String> v) {
        int id = parseId(v.get("ruleId"), "Rule ID");
        if (!MissionRuleId.validateID(id)) {
            throw new IllegalArgumentException("Rule ID \'%d\' is not valid.".formatted(id));
        }
        return id;
    }

    // Facility ID from the form; must name an existing facility.
    private int facilityId(Map<String, String> v) {
        int id = parseId(v.get("facilityId"), "Facility ID");
        if (facility(id).isEmpty()) {
            throw new IllegalArgumentException("No facility found with ID " + id + ".");
        }
        return id;
    }

    // Country ID from the form; must name an existing country.
    private int countryId(Map<String, String> v) {
        int id = parseId(v.get("countryId"), "Country ID");
        if (countryName(id).isEmpty()) {
            throw new IllegalArgumentException("No country found with ID " + id + ".");
        }
        return id;
    }

    // Country name for an ID, or empty when no such country exists.
    private Optional<String> countryName(int countryId) {
        return Optional.ofNullable(facilityManager.getCountry(countryId)).map(Country::getName);
    }

    private int[] briefIds(Map<String, String> v) {
        int[] ids = parseIds(v.get("briefIds"), "Brief IDs");
        for (int id : ids) {
            if (brief(id).isEmpty()) {
                throw new IllegalArgumentException("No brief found with ID " + id + ".");
            }
        }
        return ids;
    }

    private int[] agentIds(Map<String, String> v) {
        int[] ids = parseIds(v.get("agentIds"), "Agent IDs");
        List<Agent> agents = new java.util.ArrayList<>();
        for (int id : ids) {
            agents.add(agent(id).orElseThrow(
                    () -> new IllegalArgumentException("No agent found with ID " + id + ".")));
        }
        AssignmentRules.requireAssignable(agents);
        return ids;
    }

    private static int parseId(String text, String label) {
        if (text != null)
        {
            try {
                int id = Integer.parseInt(text.trim());
                if (id > 0) {
                    return id;
                }
            } catch (NumberFormatException ignored) {
                // falls through to the error below
            }
        }
        throw new IllegalArgumentException(label + " must be a positive whole number.");
    }

    // "1, 2,3" -> {1, 2, 3}; blank -> {}. Duplicates are kept once.
    private static int[] parseIds(String text, String label) {
        if (text == null) {
            return new int[0];
        }
        List<Integer> ids = new ArrayList<>();
        for (String part : text.split(",")) {
            if (!part.isBlank()) {
                int id = parseId(part, label);
                if (!ids.contains(id)) {
                    ids.add(id);
                }
            }
        }
        return ids.stream().mapToInt(Integer::intValue).toArray();
    }

    private static String joinIds(int[] ids) {
        return String.join(", ", Arrays.stream(ids).mapToObj(String::valueOf).toList());
    }

    // Ordered map from alternating name/value pairs; null values become "".
    private static Map<String, String> values(String... pairs) {
        Map<String, String> map = new LinkedHashMap<>();
        for (int i = 0; i < pairs.length; i += 2) {
            map.put(pairs[i], pairs[i + 1] == null ? "" : pairs[i + 1]);
        }
        return map;
    }

    private static String orNA(String value) {
        return value == null ? "N/A" : value;
    }
}
