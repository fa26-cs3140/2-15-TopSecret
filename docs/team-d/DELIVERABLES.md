# HW8 Team D deliverables and handoff

Team D owns c (mission-scoped brief creation) and d (new-message indicator).
Shared base: NewDatabaseManagerRefactor 69f02ac. This feature branch must be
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

Dillon: g/h is integrated and tested. Agent status/history and all formerly
pending tests are enabled. The schema/ERD includes agent_mission_history.
A controller unit regression now verifies nonempty current/past history labels;
full-suite and unit-task method coverage both meet 100%.

Feature a/b owner: the c flow appends a brief without changing mission rules,
status, or agent assignments. It must remain available for inactive missions.
Preserve createLinkedBrief's atomic link/audit boundary when changing mission
persistence, and rerun MissionBriefNotificationsIntegrationTest after merging.

Messaging/portrait/audit owners: c/d preserves existing messaging privacy and
read flags, styling, and record forms. Shared edit forms accept an unread-count
supplier; keep it when merging new forms. No browser JavaScript is added.

Features a/b/e/f/i owners: the fetched shared code does not yet implement
mission rules/status selectors, audit user/date controls, mission brief JSON
export, or portrait upload/display. Coordinate their implementation and update
shared diagrams/schema/wireframes when those features change the system.

All members: merge/retest the integrated submission branch and personally run
the built application. Shared wireframes describe the current implemented
branch, including completed g/h. New feature changes need corresponding
documentation updates before submission. Do not interpret the Team D success as completion of all
nine HW8 features. See VERIFICATION.md for exact results and limitations.
