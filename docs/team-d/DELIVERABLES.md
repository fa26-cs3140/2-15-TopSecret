# HW8 Team D deliverables and handoff

Team D owns c (mission-scoped brief creation) and d (new-message indicator).
Shared base: NewDatabaseManagerRefactor 4ecac55. This feature branch must be
reviewed/merged before its results describe the submission branch.

- Week 1: scoped backlog, design/class/ERD/wireframe relationships, persistence
  and unread-service contracts, and draft acceptance tests.
- Week 2: validated mission form, terminal prompt, atomic content/link/audit,
  recipient-only persistent unread indicators, regression/concurrency/system
  tests, current documentation and PDFs.
- Passwords remain in ciphered files. No table is added by c/d; existing
  j_mission_briefs and agent_messages read state are reused.
- Roster includes all supplied computing IDs and GitHub names.
- Frequent focused commits preserve teammate history and code.

## Team handoff

Dillon: your g/h stubs and draft tests remain unchanged. MissionHistoryStore's
three methods, MissionHistoryView.section, AssignmentRules.requireAssignable,
AppController.missionHistory, and MissionHistoryEntry construction are still
uncovered because g/h is unfinished. Twenty draft tests remain disabled.
Please finish/enable these before claiming HW8 whole-project coverage is 100%.

Feature a/b owner: the c flow appends a brief without changing mission rules,
status, or agent assignments. It must remain available for inactive missions.
Preserve createLinkedBrief's atomic link/audit boundary when changing mission
persistence, and rerun MissionBriefNotificationsIntegrationTest after merging.

Messaging/portrait/audit owners: c/d preserves existing messaging privacy and
read flags, styling, and record forms. Shared edit forms accept an unread-count
supplier; keep it when merging new forms. No browser JavaScript is added.

All members: merge/retest the integrated submission branch and personally run
the built application. Shared wireframes describe the current implemented
branch; planned g/h wireframes must be checked against the completed
implementation before submission. Do not interpret the Team D success as completion of all
nine HW8 features. See VERIFICATION.md for exact results and limitations.
