package org.controller;

import org.managers.RecordEditor;
import org.managers.AgentManager;
import org.managers.BriefManager;
import org.managers.FacilityManager;
import org.managers.MissionManager;
import org.model.AuditLogEntry;
import org.managers.AuditLogService;
import org.model.RecordType;
import org.model.UserAccount;
import org.model.Mission.MissionRuleId;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.model.Agent;
import org.model.Brief;
import org.model.Country;
import org.model.Facility;
import org.model.Mission;
import org.mockito.ArgumentCaptor;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.AdditionalMatchers.aryEq;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AppControllerTest {

    @Mock
    private BriefManager briefManager;

    @Mock
    private AgentManager agentManager;

    @Mock
    private FacilityManager facilityManager;

    @Mock 
    private MissionManager missionManager;

    @Mock
    private AuditLogService auditLog;

    @Mock
    private RecordEditor.Store<Object> changes;

    private AppController controller;

    private final UserAccount admin = new UserAccount("pat", true);
    private final UserAccount standard = new UserAccount("agent_7", false);

    @BeforeEach
    void setUp() {
        controller = new AppController(briefManager, agentManager, missionManager, facilityManager, auditLog, changes);
    }

    @Test
    void constructorRejectsNullArguments() {
        assertThrows(IllegalArgumentException.class,
                () -> new AppController(null, agentManager, missionManager, facilityManager, auditLog));
        assertThrows(IllegalArgumentException.class,
                () -> new AppController(briefManager, null, missionManager,  facilityManager, auditLog));
        assertThrows(IllegalArgumentException.class,
                () -> new AppController(briefManager, agentManager, missionManager, null, auditLog));
        assertThrows(IllegalArgumentException.class,
                () -> new AppController(briefManager, agentManager, missionManager, facilityManager, null));
    }

    @Test
    void listBriefsShowsIdsAndTitles() {
        when(briefManager.getRecords("id", "%")).thenReturn(List.of(
                new Brief(1, "Operation Sandtrap", "1970-11-03", "Bug the pouch.", null),
                new Brief(2, "The Munich Lead", "1972-09-15", "Find the cell.", null)));

        String text = controller.listRecords(RecordType.BRIEF);

        assertTrue(text.contains("1. Operation Sandtrap"));
        assertTrue(text.contains("2. The Munich Lead"));
    }

    @Test
    void listFacilitiesShowsAbbreviations() {
        when(facilityManager.getRecords("id", "%")).thenReturn(List.of(new Facility(1, "Blackwood Annex", "BA", 62)));
        when(facilityManager.getCountry(62)).thenReturn(new Country("France", 62, new Facility[0]));

        assertTrue(controller.listRecords(RecordType.FACILITY).contains("1. Blackwood Annex (BA) [France]"));
    }

    @Test
    void listFacilitiesWithMissingCountryStillShows() {
        when(facilityManager.getRecords("id", "%")).thenReturn(List.of(new Facility(1, "Blackwood Annex", "BA", 1)));

        assertEquals("1. Blackwood Annex (BA)", controller.listRecords(RecordType.FACILITY));
    }

    @Test
    void emptyListShowsMessage() {
        when(agentManager.getRecords("id", "%")).thenReturn(List.of());

        assertTrue(controller.listRecords(RecordType.AGENT).contains("No agents are available."));
    }

    @Test
    void readRecordShowsDetailsAndIsAudited() {
        when(agentManager.getRecords("id", "%")).thenReturn(List.of(
                new Agent(4, "Jackal", "1991-02-11", null, null, 1)));

        String text = controller.readRecord(RecordType.AGENT, 4, standard);

        assertTrue(text.contains("Name: Jackal"));
        assertTrue(text.contains("Date of death: N/A"));
        verify(auditLog).log("agent_7", "READ", "AGENT", "4");
    }

    @Test
    void agentDetailDistinguishesCurrentAndPastMissionHistory() {
        when(agentManager.getRecords("id", "%")).thenReturn(List.of(
                new Agent(4, "Jackal", "1991-02-11", null, null, 1)));
        when(agentManager.getMissionHistory(4)).thenReturn(List.of(
                new org.model.MissionHistoryEntry(2, "Recon", false),
                new org.model.MissionHistoryEntry(7, "Sandtrap", true)));

        String text = controller.readRecord(RecordType.AGENT, 4, standard);

        assertTrue(text.contains("Mission history: Recon (past), Sandtrap (current)"));
        verify(agentManager).getMissionHistory(4);
        verify(auditLog).log("agent_7", "READ", "AGENT", "4");
    }

    @Test
    void readFacilityShowsItsCountry() {
        when(facilityManager.getRecords("id", "%")).thenReturn(List.of(new Facility(2, "Rose Garden", "RG", 62)));
        when(facilityManager.getCountry(62)).thenReturn(new Country("France", 62, new Facility[0]));

        assertTrue(controller.readRecord(RecordType.FACILITY, 2, standard).contains("Country: France"));
    }

    @Test
    void readUnknownRecordIsNotAudited() {
        when(briefManager.getRecords("id", "%")).thenReturn(List.of());

        assertTrue(controller.readRecord(RecordType.BRIEF, 99, standard).contains("No brief found with ID 99."));
        verify(auditLog, never()).log(any(), any(), any(), any());
    }

    @Test
    void adminSeesAuditLog() {
        when(auditLog.getAuditLog()).thenReturn(List.of(
                new AuditLogEntry(1, "pat", "READ", "BRIEF", "2", LocalDateTime.of(2026, 11, 2, 9, 30))));

        String text = controller.auditLog(admin);

        assertTrue(text.contains("pat"));
        assertTrue(text.contains("READ"));
        assertTrue(text.contains("BRIEF 2"));
    }

    @Test
    void emptyAuditLogShowsMessage() {
        when(auditLog.getAuditLog()).thenReturn(List.of());

        assertTrue(controller.auditLog(admin).contains("No audit entries have been recorded."));
    }

    @Test
    void standardUserCannotSeeAuditLog() {
        assertTrue(controller.auditLog(standard).contains("Access denied"));
        verify(auditLog, never()).getAuditLog();
    }

    // ---- HW7 editing ----

    @Test
    void onlyAdminsCanEdit() {
        assertTrue(controller.canEdit(admin));
        assertFalse(controller.canEdit(standard));
        assertFalse(controller.canEdit(null));
    }

    @Test
    void standardUserCannotCreateOrUpdate() {
        Map<String, String> values = Map.of("title", "Op", "date", "2026-01-01", "text", "Go");

        assertThrows(SecurityException.class, () -> controller.createRecord(RecordType.BRIEF, values, standard));
        assertThrows(SecurityException.class, () -> controller.updateRecord(RecordType.BRIEF, 1, values, standard));
        assertThrows(SecurityException.class, () -> controller.createRecord(RecordType.BRIEF, values, null));
        verifyNoInteractions(briefManager, auditLog);
    }

    @Test
    void adminCreatesBriefAndLogsCreate() {
        when(changes.create(any(Brief.class), any())).thenReturn(101);

        int id = controller.createRecord(RecordType.BRIEF,
                Map.of("title", "Op Nightfall", "date", "2026-01-01", "text", "Watch the port."), admin);

        assertEquals(101, id);
        verify(changes).create(any(), argThat(event -> event.username().equals("pat") && event.action().equals("CREATE")
                && event.type() == RecordType.BRIEF));
    }

    @Test
    void createRejectsMissingRequiredField() {
        assertThrows(IllegalArgumentException.class,
                () -> controller.createRecord(RecordType.BRIEF, Map.of("title", "Op", "text", "Go"), admin));
        verifyNoInteractions(auditLog);
    }

    @Test
    void adminUpdatesAgentAndLogsUpdate() {
        when(changes.update(anyInt(), any(), any())).thenReturn(true);
        when(agentManager.getRecords("id", "%"))
                .thenReturn(List.of(new Agent(2, "Ghost", "1992-11-22", null, null, 2)));
        when(facilityManager.getRecords("id", "%")).thenReturn(List.of(new Facility(3, "Rose Garden", "RG", 1)));

        controller.updateRecord(RecordType.AGENT, 2, Map.of("name", "Ghost", "dateOfBirth", "1992-11-22",
                "dateOfDeath", "", "notes", "Back in the field", "facilityId", "3", "status", "Active"), admin);

        verify(changes).update(eq(2), any(), argThat(event -> event.username().equals("pat") && event.action().equals("UPDATE")
                && event.type() == RecordType.AGENT));
    }

    @Test
    void updateRejectsUnknownId() {
        when(agentManager.getRecords("id", "%")).thenReturn(List.of());

        assertThrows(IllegalArgumentException.class, () -> controller.updateRecord(RecordType.AGENT, 99,
                Map.of("name", "X", "dateOfBirth", "1990-01-01", "facilityId", "1"), admin));
    }

    @Test
    void formValuesReturnCurrentRecordFields() {
        when(facilityManager.getRecords("id", "%")).thenReturn(List.of(new Facility(1, "Blackwood Annex", "BA", 1)));

        assertEquals(Map.of("name", "Blackwood Annex", "abbreviation", "BA", "countryId", "1"),
                controller.formValues(RecordType.FACILITY, 1));
        assertNull(controller.formValues(RecordType.FACILITY, 9));
    }

    @Test
    void constructorRejectsNullMissionManager() {
        assertThrows(IllegalArgumentException.class,
                () -> new AppController(briefManager, agentManager, null, facilityManager, auditLog));
    }

    @Test
    void adminCreatesMissionWithBriefsAndAgents() {
        when(briefManager.getRecords("id", "%")).thenReturn(List.of(
                new Brief(1, "One", "2020-01-01", "a", null), new Brief(2, "Two", "2020-01-02", "b", null)));
        when(agentManager.getRecords("id", "%")).thenReturn(List.of(new Agent(2, "Ghost", "1992-11-22", null, null, 1)));
        when(facilityManager.getRecords("id", "%")).thenReturn(List.of(new Facility(1, "Blackwood Annex", "BA", 1)));
        when(changes.create(any(Mission.class), any())).thenReturn(7);

        int id = controller.createRecord(RecordType.MISSION, Map.of("title", " Joint Op ", "facilityId", "1",
                "briefIds", "1, 2, 2,", "agentIds", "2", "ruleId", "1", "active", "1"), admin);

        ArgumentCaptor<Mission> saved = ArgumentCaptor.forClass(Mission.class);
        verify(changes).create(saved.capture(), any());
        assertEquals("Joint Op", saved.getValue().getTitle());
        assertArrayEquals(new int[]{1, 2}, saved.getValue().getBriefIds());
        assertArrayEquals(new int[]{2}, saved.getValue().getAgentIds());
        assertEquals(7, id);
        verify(changes).create(any(), argThat(event -> event.username().equals("pat") && event.action().equals("CREATE")
                && event.type() == RecordType.MISSION));
    }

    @Test
    void createRejectsUnknownOrMalformedIds() {
        assertEquals("No brief found with ID 5.", assertThrows(IllegalArgumentException.class,
                () -> controller.createRecord(RecordType.MISSION, Map.of("title", "Op", "facilityId", "1",
                        "briefIds", "5", "ruleId", "1", "active", "1"), admin)).getMessage());
        assertThrows(IllegalArgumentException.class, () -> controller.createRecord(RecordType.MISSION,
                Map.of("title", "Op", "facilityId", "1", "briefIds", "1, x", "ruleId", "1", "active", "1"), admin));
        assertEquals("No agent found with ID 9.", assertThrows(IllegalArgumentException.class,
                () -> controller.createRecord(RecordType.MISSION, Map.of("title", "Op", "facilityId", "1",
                        "agentIds", "9", "ruleId", "1", "active", "1"), admin)).getMessage());
        assertThrows(IllegalArgumentException.class, () -> controller.createRecord(RecordType.AGENT,
                Map.of("name", "X", "dateOfBirth", "1990-01-01", "facilityId", "abc", "status", "Active"), admin));
        assertEquals("Facility ID must be a positive whole number.", assertThrows(IllegalArgumentException.class,
                () -> controller.createRecord(RecordType.AGENT, Map.of("name", "X", "dateOfBirth", "1990-01-01",
                        "facilityId", "0", "status", "Active"), admin)).getMessage());
        assertEquals("No facility found with ID 4.", assertThrows(IllegalArgumentException.class,
                () -> controller.createRecord(RecordType.AGENT, Map.of("name", "X", "dateOfBirth", "1990-01-01",
                        "facilityId", "4", "status", "Active"), admin)).getMessage());
        verifyNoInteractions(auditLog);
    }

    @Test
    void adminCreatesAgentAndFacility() {
        when(facilityManager.getRecords("id", "%")).thenReturn(List.of(new Facility(1, "Blackwood Annex", "BA", 1)));
        when(changes.create(any(Agent.class), any())).thenReturn(11);
        when(changes.create(any(Facility.class), any())).thenReturn(7);

        assertEquals(11, controller.createRecord(RecordType.AGENT, Map.of("name", "Nova", "dateOfBirth", "1999-09-09",
                "dateOfDeath", "", "facilityId", "1", "status", "Active"), admin));
        when(facilityManager.getCountry(66)).thenReturn(new Country("Germany", 66, new Facility[0]));
        assertEquals(7, controller.createRecord(RecordType.FACILITY, Map.of("name", "Glass House",
                "abbreviation", "GH", "countryId", "66"), admin));
        verify(changes).create(any(Agent.class), argThat(event -> event.username().equals("pat")
                && event.action().equals("CREATE") && event.type() == RecordType.AGENT));
        verify(changes).create(argThat(record -> record instanceof Facility facility && facility.getCountryID() == 66),
                argThat(event -> event.username().equals("pat") && event.action().equals("CREATE")
                        && event.type() == RecordType.FACILITY));
    }

    @Test
    void adminUpdatesMissionAndReplacesAssignments() {
        when(changes.update(anyInt(), any(), any())).thenReturn(true);
        when(missionManager.getRecords("id", "%")).thenReturn(List.of(new Mission(4, "Op", new int[]{1},
                new int[]{2}, 1, MissionRuleId.MOSCOW, true)));
        when(briefManager.getRecords("id", "%")).thenReturn(List.of(new Brief(3, "Three", "2020-01-03", "c", null)));
        when(facilityManager.getRecords("id", "%")).thenReturn(List.of(new Facility(1, "Blackwood Annex", "BA", 1)));

        controller.updateRecord(RecordType.MISSION, 4, Map.of("title", "Op 2", "facilityId", "1", "briefIds", "3",
                "agentIds", "", "ruleId", "1", "active", "1"), admin);

        ArgumentCaptor<Object> updated = ArgumentCaptor.forClass(Object.class);
        verify(changes).update(eq(4), updated.capture(), any());
        Mission saved = (Mission) updated.getValue();
        assertEquals("Op 2", saved.getTitle());
        assertArrayEquals(new int[]{3}, saved.getBriefIds());
        assertArrayEquals(new int[]{}, saved.getAgentIds());
        verify(changes).update(eq(4), any(), argThat(event -> event.username().equals("pat") && event.action().equals("UPDATE")
                && event.type() == RecordType.MISSION));
    }

    @Test
    void adminUpdatesBriefAndFacility() {
        when(changes.update(anyInt(), any(), any())).thenReturn(true);
        when(briefManager.getRecords("id", "%")).thenReturn(List.of(new Brief(1, "Old", "2020-01-01", "a", null)));
        when(facilityManager.getRecords("id", "%")).thenReturn(List.of(new Facility(2, "Rose Garden", "RG", 1)));

        controller.updateRecord(RecordType.BRIEF, 1, Map.of("title", "New", "date", "2021-02-03", "text", "b"), admin);
        when(facilityManager.getCountry(62)).thenReturn(new Country("France", 62, new Facility[0]));
        controller.updateRecord(RecordType.FACILITY, 2, Map.of("name", "Rose Garden", "abbreviation", "RGN",
                "countryId", "62"), admin);

        verify(changes).update(eq(1), any(Brief.class), argThat(event -> event.action().equals("UPDATE")
                && event.type() == RecordType.BRIEF));
        verify(changes).update(eq(2), argThat(record -> record instanceof Facility facility
                        && facility.getCountryID() == 62 && facility.getAbbreviation().equals("RGN")),
                argThat(event -> event.username().equals("pat") && event.action().equals("UPDATE")
                        && event.type() == RecordType.FACILITY));
        verifyNoInteractions(auditLog);
    }

    @Test
    void invalidUpdateSavesNothing() {
        when(briefManager.getRecords("id", "%")).thenReturn(List.of(new Brief(1, "Old", "2020-01-01", "a", null)));

        assertThrows(IllegalArgumentException.class, () -> controller.updateRecord(RecordType.BRIEF, 1,
                Map.of("title", "New", "date", "not-a-date", "text", "b"), admin));
        verify(briefManager, never()).updateRecord(anyString(), anyString(), anyString(), any());
        verifyNoInteractions(auditLog);
    }

    @Test
    void formValuesForBriefAgentAndMission() {
        when(briefManager.getRecords("id", "%")).thenReturn(List.of(new Brief(1, "Op", "2020-01-01", "Go", null)));
        when(agentManager.getRecords("id", "%")).thenReturn(List.of(new Agent(2, "Ghost", "1992-11-22", null, null, 3)));
        when(missionManager.getRecords("id", "%")).thenReturn(List.of(new Mission(4, "Joint", new int[]{1, 2},
                new int[]{}, 1, MissionRuleId.MOSCOW, true)));

        assertEquals(Map.of("title", "Op", "date", "2020-01-01", "text", "Go"), controller.formValues(RecordType.BRIEF, 1));
        assertEquals(Map.of("name", "Ghost", "dateOfBirth", "1992-11-22", "dateOfDeath", "", "notes", "",
                "facilityId", "3", "status", "Active"), controller.formValues(RecordType.AGENT, 2));
        assertEquals(Map.of("title", "Joint", "facilityId", "1", "briefIds", "1, 2", "agentIds", "", "ruleId", "1", "active", "true"),
                controller.formValues(RecordType.MISSION, 4));
    }

    @Test
    void facilityNeedsAnExistingCountry() {
        assertEquals("No country found with ID 197.", assertThrows(IllegalArgumentException.class,
                () -> controller.createRecord(RecordType.FACILITY, Map.of("name", "X", "abbreviation", "X",
                        "countryId", "197"), admin)).getMessage());
        assertThrows(IllegalArgumentException.class, () -> controller.createRecord(RecordType.FACILITY,
                Map.of("name", "X", "abbreviation", "X"), admin));
        verifyNoInteractions(auditLog);
    }
    @Test
    void countryFormsAndWritesUseTheTransactionalStore() {
        when(facilityManager.getCountry(197)).thenReturn(new Country("New islands", 197, new Facility[0]));
        when(changes.create(any(Country.class), any())).thenReturn(197);
        when(changes.update(eq(197), any(Country.class), any())).thenReturn(true);

        assertEquals(Map.of("name", "New islands"), controller.formValues(RecordType.COUNTRY, 197));
        assertEquals(197, controller.createRecord(RecordType.COUNTRY, Map.of("name", "New islands"), admin));
        controller.updateRecord(RecordType.COUNTRY, 197, Map.of("name", "Renamed islands"), admin);

        verify(changes).create(argThat(record -> record instanceof Country country
                        && country.getName().equals("New islands")),
                argThat(event -> event.type() == RecordType.COUNTRY && event.action().equals("CREATE")));
        verify(changes).update(eq(197), argThat(record -> record instanceof Country country
                        && country.getID() == 197 && country.getName().equals("Renamed islands")),
                argThat(event -> event.type() == RecordType.COUNTRY && event.action().equals("UPDATE")));
        verifyNoInteractions(auditLog);
    }

    @Test
    void countryAndMissionReadPathsAuditTheirExistingRecordAndResolveRelationships() {
        var country = new Country("France", 62, new Facility[0]);
        when(facilityManager.getCountries()).thenReturn(List.of(country));
        when(facilityManager.getCountry(62)).thenReturn(country);
        when(missionManager.getRecords("id", "%")).thenReturn(List.of(
                new Mission(7, "Recon", new int[0], new int[0], 1, MissionRuleId.MOSCOW, true)));
        assertEquals("62. France", controller.listRecords(RecordType.COUNTRY));
        assertTrue(controller.readRecord(RecordType.COUNTRY, 62, standard).contains("France"));
        assertTrue(controller.readRecord(RecordType.MISSION, 7, standard).contains("Recon"));
        assertTrue(controller.relatedRecords(RecordType.COUNTRY, 62).isEmpty());
        verify(auditLog).log("agent_7", "READ", "COUNTRY", "62");
        verify(auditLog).log("agent_7", "READ", "MISSION", "7");
    }

    @Test
    void linkedBriefAuthorizesAndValidatesMissionBeforeCallingTheAtomicStore() {
        var values = Map.of("title", "New", "date", "2026-12-04", "text", "  Body  ", "missionId", "99");
        assertThrows(SecurityException.class, () -> controller.createMissionBrief(7, values, standard));
        assertThrows(IllegalArgumentException.class, () -> controller.createMissionBrief(7, values, admin));
        verifyNoInteractions(changes);
        when(missionManager.getRecords("id", "%")).thenReturn(List.of(new Mission(7, "Recon", new int[0], new int[0], 1, MissionRuleId.MOSCOW, true)));
        when(changes.createLinkedBrief(any(), eq(7), any())).thenReturn(42);
        assertEquals(42, controller.createMissionBrief(7, values, admin));
        verify(changes).createLinkedBrief(argThat(record -> record instanceof Brief brief
                && brief.getText().equals("  Body  ")), eq(7), argThat(event -> event.username().equals("pat")
                && event.type() == RecordType.BRIEF && event.action().equals("CREATE")));
    }

    @Test
    void webAuditSortsByDateThenIdAndFiltersExactUsername() {
        LocalDateTime date = LocalDateTime.of(2026, 12, 5, 12, 0);

        when(auditLog.getAuditLog()).thenReturn(List.of(
                new AuditLogEntry(3, "pat", "READ", "BRIEF", "three", date),
                new AuditLogEntry(2, "pat2", "READ", "BRIEF", "other", date),
                new AuditLogEntry(1, "pat", "READ", "BRIEF", "one", date)
        ));

        String asc = controller.auditLog(admin, "pat", false);

        assertTrue(asc.indexOf("one") < asc.indexOf("three"));
        assertFalse(asc.contains("other"));

        String desc = controller.auditLog(admin, "pat", true);

        assertTrue(desc.indexOf("three") < desc.indexOf("one"));
        assertTrue(controller.auditLog(admin, "", false).contains("other"));
        assertTrue(controller.auditLog(admin, "nobody", false).contains("No audit entries match"));
    }

    @Test
    void webAuditRejectsNonAdminBeforeReadingStore() {
        assertTrue(controller.auditLog(standard, "pat", false).contains("Access denied"));

        verifyNoInteractions(auditLog);
    }

    @Test
    void missionDownloadReturnsOnlyLinkedBriefsAndAuditsReads() {

        when(missionManager.getRecords("id", "%")).thenReturn(List.of(new Mission(7, "Recon", new int[]{2}, new int[0], 1, MissionRuleId.MOSCOW, true)));

        Brief brief = new Brief(2, "Notes", "2026-12-05", "Text", null);

        when(briefManager.getMissionBriefs(7)).thenReturn(List.of(brief));

        assertEquals(List.of(brief), controller.missionBriefsForDownload(7, standard).orElseThrow());

        verify(auditLog).log("agent_7", "READ", "MISSION", "7");
        verify(auditLog).log("agent_7", "READ", "BRIEF", "2");
    }

    @Test
    void missionDownloadRejectsMissingMissionAndAnonymousUser() {

        assertThrows(SecurityException.class, () -> controller.missionBriefsForDownload(7, null));

        when(missionManager.getRecords("id", "%")).thenReturn(List.of());

        assertTrue(controller.missionBriefsForDownload(7, standard).isEmpty());

        verifyNoInteractions(briefManager, auditLog);
    }

    @Test
    void webAuditReturnsMessageWhenNoEntriesExist() {
        when(auditLog.getAuditLog()).thenReturn(List.of());

        assertEquals("No audit entries have been recorded.", controller.auditLog(admin, "", false));
    }

    @Test
    void webAuditHandlesNullEntries() {
        when(auditLog.getAuditLog()).thenReturn(null);

        assertEquals("No audit entries have been recorded.", controller.auditLog(admin, "", false));
    }

    @Test
    void webAuditAcceptsNullAndBlankUsernameFilters() {
        LocalDateTime date = LocalDateTime.of(2026, 12, 5, 12, 0);

        when(auditLog.getAuditLog()).thenReturn(List.of(
                new AuditLogEntry(1, "pat", "READ", "BRIEF", "one", date)
        ));

        assertTrue(controller.auditLog(admin, null, false).contains("BRIEF one"));

        assertTrue(controller.auditLog(admin, "   ", false).contains("BRIEF one"));
    }

    @Test
    void webAuditTreatsSqlInjectionInputAsLiteralUsername() {
        LocalDateTime date = LocalDateTime.of(2026, 12, 5, 12, 0);

        when(auditLog.getAuditLog()).thenReturn(List.of(new AuditLogEntry(1, "pat", "READ", "BRIEF", "one", date)));

        String result = controller.auditLog(admin, "' OR 1=1 --", false);

        assertEquals("No audit entries match the selected user.", result);
    }

    @Test
    void missionDownloadReturnsEmptyListForExistingEmptyMission() {
        when(missionManager.
                getRecords("id", "%"))
                .thenReturn(List.of(new Mission(7, "Recon", new int[0], new int[0], 1, MissionRuleId.MOSCOW, true)));

        when(briefManager.getMissionBriefs(7)).thenReturn(List.of());

        var result = controller.missionBriefsForDownload(7, standard);

        assertTrue(result.isPresent());
        assertTrue(result.orElseThrow().isEmpty());

        verify(auditLog).log("agent_7", "READ", "MISSION", "7");

        verify(auditLog, never()).log(
                eq("agent_7"),
                eq("READ"),
                eq("BRIEF"),
                anyString()
        );
    }
    @Test
    void malformedMissionActivityIsRejectedBeforeAnySave() {
        when(facilityManager.getRecords("id", "%")).thenReturn(List.of(new Facility(1, "HQ", "HQ", 1)));
        assertThrows(IllegalArgumentException.class, () -> controller.createRecord(RecordType.MISSION,
                Map.of("title", "Recon", "facilityId", "1", "ruleId", "1", "active", "garbage"), admin));
        verifyNoInteractions(changes);
    }

}
